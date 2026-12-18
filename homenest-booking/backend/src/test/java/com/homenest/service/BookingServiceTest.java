package com.homenest.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.homenest.exception.ApiException;
import com.homenest.model.Booking;
import com.homenest.model.BookingStatus;
import com.homenest.model.Room;
import com.homenest.model.RoomType;
import com.homenest.repository.BookingRepository;
import com.homenest.repository.RoomRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class BookingServiceTest {
  private BookingRepository bookingRepository;
  private RoomRepository roomRepository;
  private BookingService bookingService;

  @BeforeEach
  void setUp() {
    bookingRepository = mock(BookingRepository.class);
    roomRepository = mock(RoomRepository.class);
    bookingService = new BookingService(bookingRepository, roomRepository, "2026-12-18");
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
    int nights = (int) java.time.temporal.ChronoUnit.DAYS.between(inDate, outDate);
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
    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED); // 2 nights
    Booking b6 = booking(6L, r1, "2026-12-22", "2026-12-25", BookingStatus.BOOKED); // 3 nights
    Booking b3 = booking(3L, r1, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN); // 3 nights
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
}
