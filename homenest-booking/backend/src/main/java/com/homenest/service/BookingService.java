package com.homenest.service;

import com.homenest.dto.ChangeRoomRequest;
import com.homenest.dto.CreateBookingRequest;
import com.homenest.dto.DailyReportResponse;
import com.homenest.exception.ApiException;
import com.homenest.model.Booking;
import com.homenest.model.BookingStatus;
import com.homenest.model.DateChangeLog;
import com.homenest.model.Room;
import com.homenest.repository.BookingRepository;
import com.homenest.repository.DateChangeLogRepository;
import com.homenest.repository.RoomRepository;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_NIGHTS = 14;
  public static final int MAX_CHANGE_COUNT = 2;
  public static final int FREE_NOTICE_DAYS = 7;
  public static final int MIDDLE_NOTICE_DAYS = 3;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.BOOKED, BookingStatus.CHECKED_IN);

  private final BookingRepository bookingRepository;
  private final RoomRepository roomRepository;
  private final DateChangeLogRepository dateChangeLogRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      RoomRepository roomRepository,
      DateChangeLogRepository dateChangeLogRepository,
      @Value("${homenest.today:2026-12-18}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.roomRepository = roomRepository;
    this.dateChangeLogRepository = dateChangeLogRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** A stay covers the nights from check-in up to the night before check-out. Stays overlap when they share a night. */
  public static boolean staysOverlap(LocalDate checkInA, LocalDate checkOutA, LocalDate checkInB, LocalDate checkOutB) {
    return checkInA.isBefore(checkOutB) && checkInB.isBefore(checkOutA);
  }

  public List<Room> listRooms() {
    return roomRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String minNightsFilter, String dateFilter) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }
    Integer minNights = null;
    if (minNightsFilter != null && !minNightsFilter.isEmpty()) {
      if (!minNightsFilter.matches("^\\d+$")) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "minNights must be an integer >= 1");
      }
      try {
        minNights = Integer.parseInt(minNightsFilter);
      } catch (NumberFormatException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "minNights must be an integer >= 1");
      }
      if (minNights < 1) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "minNights must be an integer >= 1");
      }
    }
    LocalDate date = null;
    if (dateFilter != null && !dateFilter.isEmpty()) {
      date = parseStrictDate(dateFilter, "date");
    }

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (minNights != null) {
      final int targetMinNights = minNights;
      bookings = bookings.stream()
          .filter(b -> ChronoUnit.DAYS.between(b.getCheckInDate(), b.getCheckOutDate()) >= targetMinNights)
          .toList();
    }
    if (date != null) {
      final LocalDate targetDate = date;
      bookings = bookings.stream()
          .filter(b -> !b.getCheckInDate().isAfter(targetDate) && b.getCheckOutDate().isAfter(targetDate))
          .toList();
    }
    return bookings;
  }

  private Booking findBooking(Long bookingId) {
    return bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
  }

  public Map<String, Object> getBookingDetail(Long bookingId) {
    Booking booking = findBooking(bookingId);
    List<DateChangeLog> history = dateChangeLogRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", booking, "history", history);
  }

  public Booking checkIn(Long bookingId) {
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can be checked in");
    }
    LocalDate today = getToday();
    if (today.isBefore(booking.getCheckInDate()) || !today.isBefore(booking.getCheckOutDate())) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Check-in is only allowed from checkInDate up to the day before checkOutDate");
    }
    booking.setStatus(BookingStatus.CHECKED_IN);
    return bookingRepository.save(booking);
  }

  private boolean hasConflict(Long roomId, Long ignoredBookingId, LocalDate checkIn, LocalDate checkOut) {
    return bookingRepository.findByRoomIdAndStatusIn(roomId, ACTIVE_STATUSES).stream()
        .filter(other -> ignoredBookingId == null || !other.getId().equals(ignoredBookingId))
        .anyMatch(other -> staysOverlap(checkIn, checkOut, other.getCheckInDate(), other.getCheckOutDate()));
  }

  /** Notice >= 7 days: 0; 3-6 days: 10% of roomCharge; 0-2 days: 25% of roomCharge (rounded to VND). */
  private int calculateChangeFee(int roomCharge, long noticeDays) {
    if (noticeDays >= FREE_NOTICE_DAYS) {
      return 0;
    }
    double rate = noticeDays >= MIDDLE_NOTICE_DAYS ? 0.10 : 0.25;
    return (int) Math.round(roomCharge * rate);
  }

  @Transactional
  public Map<String, Object> changeCheckInDate(Long bookingId, String rawNewCheckInDate) {
    Booking booking = findBooking(bookingId);
    LocalDate newCheckInDate = parseStrictDate(rawNewCheckInDate, "newCheckInDate");
    LocalDate today = getToday();
    if (newCheckInDate.isBefore(today)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newCheckInDate cannot be before today");
    }
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can change check-in date");
    }
    LocalDate oldCheckInDate = booking.getCheckInDate();
    if (newCheckInDate.equals(oldCheckInDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newCheckInDate must differ from the current checkInDate");
    }
    if (oldCheckInDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Current check-in date has already passed");
    }
    if (booking.getChangeCount() >= MAX_CHANGE_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum date change limit (2) reached");
    }

    long nights = ChronoUnit.DAYS.between(oldCheckInDate, booking.getCheckOutDate());
    LocalDate newCheckOutDate = newCheckInDate.plusDays(nights);
    if (hasConflict(booking.getRoom().getId(), booking.getId(), newCheckInDate, newCheckOutDate)) {
      throw new ApiException(HttpStatus.CONFLICT, "Room is already booked by another guest for the new nights");
    }

    long noticeDays = ChronoUnit.DAYS.between(today, oldCheckInDate);
    int fee = calculateChangeFee(booking.getRoomCharge(), noticeDays);

    booking.setCheckInDate(newCheckInDate);
    booking.setCheckOutDate(newCheckOutDate);
    booking.setChangeCount(booking.getChangeCount() + 1);
    booking.setChangeFee(booking.getChangeFee() + fee);
    Booking saved = bookingRepository.save(booking);

    DateChangeLog log = new DateChangeLog();
    log.setBookingId(bookingId);
    log.setOldCheckInDate(oldCheckInDate);
    log.setNewCheckInDate(newCheckInDate);
    log.setNoticeDays((int) noticeDays);
    log.setFee(fee);
    log.setCreatedAt(today);
    dateChangeLogRepository.save(log);

    List<DateChangeLog> history = dateChangeLogRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", saved, "fee", fee, "history", history);
  }

  @Transactional
  public Map<String, Object> cancelBooking(Long bookingId) {
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can be cancelled");
    }
    LocalDate today = getToday();
    if (booking.getCheckInDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot cancel a booking whose check-in date has already passed");
    }

    long nights = ChronoUnit.DAYS.between(booking.getCheckInDate(), booking.getCheckOutDate());
    long noticeDays = ChronoUnit.DAYS.between(today, booking.getCheckInDate());
    int rawPenaltyNights = noticeDays >= FREE_NOTICE_DAYS ? 0 : (noticeDays >= MIDDLE_NOTICE_DAYS ? 1 : 2);
    int penaltyNights = (int) Math.min(rawPenaltyNights, nights);

    int cancelFee = penaltyNights * booking.getNightlyRate();
    int refundAmount = booking.getRoomCharge() - cancelFee;

    booking.setCancelFee(cancelFee);
    booking.setRefundAmount(refundAmount);
    booking.setStatus(BookingStatus.CANCELLED);
    booking.setCancelledDate(today);
    Booking saved = bookingRepository.save(booking);

    return Map.of("booking", saved, "cancelFee", cancelFee, "refundAmount", refundAmount);
  }

  /**
   * Self-decided rule (Section 4.3): allows changing to another available room of the same RoomType
   * for BOOKED or CHECKED_IN bookings while preserving original nightlyRate, roomCharge, and changeCount.
   */
  @Transactional
  public Map<String, Object> changeRoom(Long bookingId, ChangeRoomRequest request) {
    Booking booking = findBooking(bookingId);
    if (request == null || request.getNewRoomId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newRoomId is required");
    }
    if (booking.getStatus() != BookingStatus.BOOKED && booking.getStatus() != BookingStatus.CHECKED_IN) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED or CHECKED_IN bookings can change rooms");
    }
    Room targetRoom = roomRepository.findById(request.getNewRoomId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Target room not found"));
    Room currentRoom = booking.getRoom();
    if (targetRoom.getId().equals(currentRoom.getId())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newRoomId must differ from the current room");
    }
    if (targetRoom.getRoomType() != currentRoom.getRoomType()) {
      throw new ApiException(HttpStatus.CONFLICT, "Target room must have the same roomType as the current room");
    }
    if (hasConflict(targetRoom.getId(), booking.getId(), booking.getCheckInDate(), booking.getCheckOutDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Target room is already occupied for these nights");
    }

    Long previousRoomId = currentRoom.getId();
    booking.setRoom(targetRoom);
    Booking saved = bookingRepository.save(booking);
    return Map.of("booking", saved, "previousRoomId", previousRoomId, "newRoomId", targetRoom.getId());
  }

  public DailyReportResponse getDailyReport(String rawDate) {
    LocalDate reportDate = parseStrictDate(rawDate, "date");
    List<Booking> allBookings = bookingRepository.findAllByOrderByIdAsc();

    List<Booking> occupiedBookings = allBookings.stream()
        .filter(b -> b.getStatus() != BookingStatus.CANCELLED)
        .filter(b -> !b.getCheckInDate().isAfter(reportDate) && b.getCheckOutDate().isAfter(reportDate))
        .toList();

    int occupiedRooms = occupiedBookings.size();
    int totalRooms = (int) roomRepository.count();
    int occupancyRate = totalRooms == 0 ? 0 : (int) Math.round((occupiedRooms * 100.0) / totalRooms);
    int roomRevenue = occupiedBookings.stream().mapToInt(Booking::getNightlyRate).sum();
    int cancellationPenalty = allBookings.stream()
        .filter(b -> b.getStatus() == BookingStatus.CANCELLED && reportDate.equals(b.getCancelledDate()))
        .mapToInt(Booking::getCancelFee)
        .sum();

    return new DailyReportResponse(
        reportDate.toString(),
        occupiedRooms,
        totalRooms,
        occupancyRate,
        roomRevenue,
        cancellationPenalty);
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getGuestName() == null || request.getGuestName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "guestName is required");
    }
    if (request.getRoomId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "roomId is required");
    }
    Room room = roomRepository.findById(request.getRoomId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Room not found"));
    LocalDate checkInDate = parseStrictDate(request.getCheckInDate(), "checkInDate");
    LocalDate checkOutDate = parseStrictDate(request.getCheckOutDate(), "checkOutDate");
    if (checkInDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "checkInDate cannot be in the past");
    }
    if (!checkOutDate.isAfter(checkInDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "checkOutDate must be after checkInDate");
    }
    long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);
    if (nights > MAX_NIGHTS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 nights");
    }
    if (hasConflict(room.getId(), null, checkInDate, checkOutDate)) {
      throw new ApiException(HttpStatus.CONFLICT, "Room is already booked for these nights");
    }

    Booking booking = new Booking();
    booking.setRoom(room);
    booking.setGuestName(request.getGuestName().trim());
    booking.setCheckInDate(checkInDate);
    booking.setCheckOutDate(checkOutDate);
    booking.setNightlyRate(room.getNightlyRate());
    booking.setRoomCharge((int) nights * room.getNightlyRate());
    booking.setStatus(BookingStatus.BOOKED);
    return bookingRepository.save(booking);
  }
}
