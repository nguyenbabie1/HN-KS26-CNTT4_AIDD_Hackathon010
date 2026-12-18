package com.homenest.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.homenest.dto.ChangeRoomRequest;
import com.homenest.dto.DailyReportResponse;
import com.homenest.exception.ApiException;
import com.homenest.model.Booking;
import com.homenest.model.BookingStatus;
import com.homenest.model.DateChangeLog;
import com.homenest.model.Room;
import com.homenest.model.RoomType;
import com.homenest.repository.BookingRepository;
import com.homenest.repository.DateChangeLogRepository;
import com.homenest.repository.RoomRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

class BookingServiceTest {
  private BookingRepository bookingRepository;
  private RoomRepository roomRepository;
  private DateChangeLogRepository dateChangeLogRepository;
  private BookingService bookingService;

  @BeforeEach
  void setUp() {
    bookingRepository = mock(BookingRepository.class);
    roomRepository = mock(RoomRepository.class);
    dateChangeLogRepository = mock(DateChangeLogRepository.class);
    bookingService = new BookingService(bookingRepository, roomRepository, dateChangeLogRepository, "2026-12-18");
  }

  private Room room(Long id, String name, RoomType type, int rate) {
    Room r = new Room();
    r.setId(id);
    r.setName(name);
    r.setRoomType(type);
    r.setNightlyRate(rate);
    return r;
  }

  private Booking booking(Long id, Room room, String checkIn, String checkOut, BookingStatus status) {
    Booking b = new Booking();
    b.setId(id);
    b.setRoom(room);
    b.setGuestName("Guest " + id);
    LocalDate inDate = LocalDate.parse(checkIn);
    LocalDate outDate = LocalDate.parse(checkOut);
    b.setCheckInDate(inDate);
    b.setCheckOutDate(outDate);
    b.setNightlyRate(room.getNightlyRate());
    int nights = (int) ChronoUnit.DAYS.between(inDate, outDate);
    b.setRoomCharge(nights * room.getNightlyRate());
    b.setStatus(status);
    return b;
  }

  @Test
  void listBookings_dateFilterIncludesCheckInDayAndExcludesCheckOutDay() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b4 = booking(4L, r1, "2026-12-17", "2026-12-18", BookingStatus.CHECKED_IN);
    Booking b3 = booking(3L, r1, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b3, b4));

    List<Booking> result = bookingService.listBookings(null, null, "2026-12-18");
    assertEquals(List.of(1L, 3L), result.stream().map(Booking::getId).toList());
  }

  @Test
  void listBookings_minNightsFiltersInclusivelyAndCombinesWithStatus() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b6 = booking(6L, r1, "2026-12-22", "2026-12-25", BookingStatus.BOOKED);
    Booking b3 = booking(3L, r1, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b3, b6));

    List<Booking> result = bookingService.listBookings("BOOKED", "3", null);
    assertEquals(List.of(6L), result.stream().map(Booking::getId).toList());
  }

  @Test
  void listBookings_invalidMinNightsReturns400() {
    for (String bad : List.of("0", "-2", "2.5", "abc")) {
      ApiException ex = assertThrows(ApiException.class, () -> bookingService.listBookings(null, bad, null));
      assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
  }

  @Test
  void checkIn_succeedsOnCheckInDayAndLateBeforeCheckOut() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Booking onTime = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking late = booking(14L, r1, "2026-12-17", "2026-12-19", BookingStatus.BOOKED);
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(onTime));
    when(bookingRepository.findById(14L)).thenReturn(Optional.of(late));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    assertEquals(BookingStatus.CHECKED_IN, bookingService.checkIn(1L).getStatus());
    assertEquals(BookingStatus.CHECKED_IN, bookingService.checkIn(14L).getStatus());
  }

  @Test
  void checkIn_rejectsEarlyOnCheckoutWrongStatusOrMissing() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Booking early = booking(2L, r1, "2026-12-19", "2026-12-21", BookingStatus.BOOKED);
    Booking onCheckout = booking(40L, r1, "2026-12-16", "2026-12-18", BookingStatus.BOOKED);
    Booking cancelled = booking(11L, r1, "2026-12-18", "2026-12-20", BookingStatus.CANCELLED);
    when(bookingRepository.findById(2L)).thenReturn(Optional.of(early));
    when(bookingRepository.findById(40L)).thenReturn(Optional.of(onCheckout));
    when(bookingRepository.findById(11L)).thenReturn(Optional.of(cancelled));
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());

    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.checkIn(2L)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.checkIn(40L)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.checkIn(11L)).getStatus());
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.checkIn(999L)).getStatus());
  }

  @Test
  void changeCheckInDate_appliesFree10PercentAnd25PercentFeesOnceAndLogsHistory() {
    Room r3 = room(3L, "Room 103", RoomType.STANDARD, 500000);
    Room r4 = room(4L, "Room 104", RoomType.STANDARD, 550000);
    Room r2 = room(2L, "Room 102", RoomType.STANDARD, 450000);

    Booking notice9 = booking(5L, r3, "2026-12-27", "2026-12-29", BookingStatus.BOOKED); // 9 days -> 0%
    Booking notice4 = booking(6L, r4, "2026-12-22", "2026-12-25", BookingStatus.BOOKED); // 4 days -> 10% = 165,000
    Booking notice1 = booking(2L, r2, "2026-12-19", "2026-12-21", BookingStatus.BOOKED); // 1 day -> 25% = 225,000

    when(bookingRepository.findById(5L)).thenReturn(Optional.of(notice9));
    when(bookingRepository.findById(6L)).thenReturn(Optional.of(notice4));
    when(bookingRepository.findById(2L)).thenReturn(Optional.of(notice1));
    when(bookingRepository.findByRoomIdAndStatusIn(any(), any())).thenReturn(List.of());
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    when(dateChangeLogRepository.findByBookingIdOrderByIdAsc(any())).thenReturn(List.of());

    Map<String, Object> res5 = bookingService.changeCheckInDate(5L, "2026-12-30");
    assertEquals(0, res5.get("fee"));
    assertEquals(0, notice9.getChangeFee());
    assertEquals(1, notice9.getChangeCount());
    assertEquals(LocalDate.parse("2027-01-01"), notice9.getCheckOutDate());

    Map<String, Object> res6 = bookingService.changeCheckInDate(6L, "2026-12-26");
    assertEquals(165000, res6.get("fee"));
    assertEquals(165000, notice4.getChangeFee());
    assertEquals(1, notice4.getChangeCount());
    assertEquals(LocalDate.parse("2026-12-29"), notice4.getCheckOutDate());

    Map<String, Object> res2 = bookingService.changeCheckInDate(2L, "2026-12-28");
    assertEquals(225000, res2.get("fee"));
    assertEquals(225000, notice1.getChangeFee());

    ArgumentCaptor<DateChangeLog> logCaptor = ArgumentCaptor.forClass(DateChangeLog.class);
    verify(dateChangeLogRepository, times(3)).save(logCaptor.capture());
    List<DateChangeLog> logs = logCaptor.getAllValues();
    assertEquals(9, logs.get(0).getNoticeDays());
    assertEquals(0, logs.get(0).getFee());
    assertEquals(4, logs.get(1).getNoticeDays());
    assertEquals(165000, logs.get(1).getFee());
    assertEquals(1, logs.get(2).getNoticeDays());
    assertEquals(225000, logs.get(2).getFee());
  }

  @Test
  void changeCheckInDate_allowsAdjacentCheckoutAndIgnoresCancelledBookings() {
    Room r7 = room(7L, "Room 203", RoomType.DELUXE, 900000);
    Booking b7 = booking(7L, r7, "2026-12-20", "2026-12-22", BookingStatus.BOOKED);
    Booking b8 = booking(8L, r7, "2026-12-24", "2026-12-26", BookingStatus.BOOKED);
    when(bookingRepository.findById(7L)).thenReturn(Optional.of(b7));
    when(bookingRepository.findByRoomIdAndStatusIn(eq(7L), any())).thenReturn(List.of(b7, b8));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    when(dateChangeLogRepository.findByBookingIdOrderByIdAsc(7L)).thenReturn(List.of());

    // Moving b7 to 2026-12-22..2026-12-24 is adjacent to b8 (2026-12-24..2026-12-26) -> no conflict
    Map<String, Object> res = bookingService.changeCheckInDate(7L, "2026-12-22");
    assertEquals(LocalDate.parse("2026-12-24"), ((Booking) res.get("booking")).getCheckOutDate());

    // Overlapping b8 (2026-12-23..2026-12-25) -> 409
    ApiException conflict = assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(7L, "2026-12-23"));
    assertEquals(HttpStatus.CONFLICT, conflict.getStatus());
  }

  @Test
  void changeCheckInDate_enforcesLimitStatusPastDatesAndValidation() {
    Room r2 = room(2L, "Room 102", RoomType.STANDARD, 450000);
    Booking maxed = booking(9L, r2, "2026-12-23", "2026-12-25", BookingStatus.BOOKED);
    maxed.setChangeCount(2);
    Booking past = booking(14L, r2, "2026-12-17", "2026-12-19", BookingStatus.BOOKED);
    Booking checkedIn = booking(3L, r2, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);
    Booking normal = booking(1L, r2, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);

    when(bookingRepository.findById(9L)).thenReturn(Optional.of(maxed));
    when(bookingRepository.findById(14L)).thenReturn(Optional.of(past));
    when(bookingRepository.findById(3L)).thenReturn(Optional.of(checkedIn));
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(normal));
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());

    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(999L, "2026-12-25")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(1L, "2026-02-30")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(1L, "2026-12-17")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(1L, "2026-12-18")).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(3L, "2026-12-25")).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(14L, "2026-12-25")).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(9L, "2026-12-28")).getStatus());
  }

  @Test
  void cancelBooking_computesPenaltyAndCapsByStayNights() {
    Room r3 = room(3L, "Room 103", RoomType.STANDARD, 500000);
    Room r4 = room(4L, "Room 104", RoomType.STANDARD, 550000);
    Room r6 = room(6L, "Room 202", RoomType.DELUXE, 850000);

    Booking notice9 = booking(5L, r3, "2026-12-27", "2026-12-29", BookingStatus.BOOKED); // >=7 -> 0 nights
    Booking notice4 = booking(6L, r4, "2026-12-22", "2026-12-25", BookingStatus.BOOKED); // 3-6 -> 1 night = 550,000
    Booking notice2 = booking(12L, r3, "2026-12-20", "2026-12-23", BookingStatus.BOOKED); // 0-2 -> 2 nights = 1,000,000
    Booking oneNight = booking(13L, r6, "2026-12-19", "2026-12-20", BookingStatus.BOOKED); // 1 night capped -> 850,000, refund 0

    when(bookingRepository.findById(5L)).thenReturn(Optional.of(notice9));
    when(bookingRepository.findById(6L)).thenReturn(Optional.of(notice4));
    when(bookingRepository.findById(12L)).thenReturn(Optional.of(notice2));
    when(bookingRepository.findById(13L)).thenReturn(Optional.of(oneNight));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    Map<String, Object> c5 = bookingService.cancelBooking(5L);
    assertEquals(0, c5.get("cancelFee"));
    assertEquals(1000000, c5.get("refundAmount"));
    assertEquals(BookingStatus.CANCELLED, notice9.getStatus());
    assertEquals(LocalDate.parse("2026-12-18"), notice9.getCancelledDate());

    Map<String, Object> c6 = bookingService.cancelBooking(6L);
    assertEquals(550000, c6.get("cancelFee"));
    assertEquals(1100000, c6.get("refundAmount"));

    Map<String, Object> c12 = bookingService.cancelBooking(12L);
    assertEquals(1000000, c12.get("cancelFee"));
    assertEquals(500000, c12.get("refundAmount"));

    Map<String, Object> c13 = bookingService.cancelBooking(13L);
    assertEquals(850000, c13.get("cancelFee"));
    assertEquals(0, c13.get("refundAmount"));

    // Cancelled booking cannot be checked in or change dates
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.checkIn(13L)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(13L, "2026-12-25")).getStatus());
  }

  @Test
  void cancelBooking_rejectsWrongStatusPastCheckInAndMissing() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Booking checkedIn = booking(3L, r1, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);
    Booking pastBooked = booking(14L, r1, "2026-12-17", "2026-12-19", BookingStatus.BOOKED);
    when(bookingRepository.findById(3L)).thenReturn(Optional.of(checkedIn));
    when(bookingRepository.findById(14L)).thenReturn(Optional.of(pastBooked));
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());

    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.cancelBooking(3L)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.cancelBooking(14L)).getStatus());
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.cancelBooking(999L)).getStatus());
  }

  @Test
  void changeRoom_allowsSameTierForBookedAndCheckedInAndPreservesPriceAndCount() {
    Room r5 = room(5L, "Room 201", RoomType.DELUXE, 800000);
    Room r7 = room(7L, "Room 203", RoomType.DELUXE, 900000);
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Booking b3 = booking(3L, r5, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);
    Booking cancelled = booking(11L, r1, "2026-12-22", "2026-12-24", BookingStatus.CANCELLED);

    when(bookingRepository.findById(3L)).thenReturn(Optional.of(b3));
    when(bookingRepository.findById(11L)).thenReturn(Optional.of(cancelled));
    when(roomRepository.findById(7L)).thenReturn(Optional.of(r7));
    when(roomRepository.findById(1L)).thenReturn(Optional.of(r1));
    when(roomRepository.findById(5L)).thenReturn(Optional.of(r5));
    when(bookingRepository.findByRoomIdAndStatusIn(eq(7L), any())).thenReturn(List.of());
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    ChangeRoomRequest reqSameTier = new ChangeRoomRequest();
    reqSameTier.setNewRoomId(7L);
    Map<String, Object> result = bookingService.changeRoom(3L, reqSameTier);
    assertEquals(5L, result.get("previousRoomId"));
    assertEquals(7L, result.get("newRoomId"));
    assertEquals(7L, b3.getRoom().getId());
    assertEquals(800000, b3.getNightlyRate());
    assertEquals(2400000, b3.getRoomCharge());
    assertEquals(0, b3.getChangeCount());

    // Different tier -> 409
    ChangeRoomRequest reqDiffTier = new ChangeRoomRequest();
    reqDiffTier.setNewRoomId(1L);
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeRoom(3L, reqDiffTier)).getStatus());

    // Same room -> 400
    ChangeRoomRequest reqSameRoom = new ChangeRoomRequest();
    reqSameRoom.setNewRoomId(7L);
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.changeRoom(3L, reqSameRoom)).getStatus());

    // Cancelled booking -> 409
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeRoom(11L, reqDiffTier)).getStatus());

    // Missing newRoomId -> 400
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.changeRoom(3L, new ChangeRoomRequest())).getStatus());

    // Target room occupied -> 409; missing room / booking -> 404
    Room r2 = room(2L, "Room 102", RoomType.STANDARD, 450000);
    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b2 = booking(2L, r2, "2026-12-19", "2026-12-21", BookingStatus.BOOKED);
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(b1));
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    when(roomRepository.findById(2L)).thenReturn(Optional.of(r2));
    when(roomRepository.findById(999L)).thenReturn(Optional.empty());
    when(bookingRepository.findByRoomIdAndStatusIn(eq(2L), any())).thenReturn(List.of(b2));

    ChangeRoomRequest reqOccupied = new ChangeRoomRequest();
    reqOccupied.setNewRoomId(2L);
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeRoom(1L, reqOccupied)).getStatus());

    ChangeRoomRequest reqMissingRoom = new ChangeRoomRequest();
    reqMissingRoom.setNewRoomId(999L);
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.changeRoom(1L, reqMissingRoom)).getStatus());
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.changeRoom(999L, reqOccupied)).getStatus());
  }

  @Test
  void getBookingDetail_returnsBookingAndHistoryAndRejectsMissing() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    DateChangeLog log = new DateChangeLog();
    log.setId(10L);
    log.setBookingId(1L);
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(b1));
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    when(dateChangeLogRepository.findByBookingIdOrderByIdAsc(1L)).thenReturn(List.of(log));

    Map<String, Object> detail = bookingService.getBookingDetail(1L);
    assertSame(b1, detail.get("booking"));
    assertEquals(1, ((List<?>) detail.get("history")).size());
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.getBookingDetail(999L)).getStatus());
  }

  @Test
  void getDailyReport_computesOccupancyHalfUpRevenueAndCancellationPenalty() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Room r5 = room(5L, "Room 201", RoomType.DELUXE, 800000);
    Room r8 = room(8L, "Room 204", RoomType.DELUXE, 1000000);

    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b3 = booking(3L, r5, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);
    Booking b14 = booking(14L, r8, "2026-12-17", "2026-12-19", BookingStatus.BOOKED);
    Booking b4 = booking(4L, r5, "2026-12-17", "2026-12-18", BookingStatus.CHECKED_IN); // checkOut on 18 -> excluded
    Booking b11 = booking(11L, r1, "2026-12-18", "2026-12-20", BookingStatus.CANCELLED);
    b11.setCancelFee(400000);
    b11.setCancelledDate(LocalDate.parse("2026-12-18"));

    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b3, b4, b11, b14));
    when(roomRepository.count()).thenReturn(8L);

    DailyReportResponse report = bookingService.getDailyReport("2026-12-18");
    assertEquals("2026-12-18", report.getDate());
    assertEquals(3, report.getOccupiedRooms());
    assertEquals(8, report.getTotalRooms());
    assertEquals(38, report.getOccupancyRate()); // 3/8 = 37.5 -> 38
    assertEquals(2200000, report.getRoomRevenue());
    assertEquals(400000, report.getCancellationPenalty());

    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.getDailyReport(null)).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.getDailyReport("2026-13-01")).getStatus());
  }
}
