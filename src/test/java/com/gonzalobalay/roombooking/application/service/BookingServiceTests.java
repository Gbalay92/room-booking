package com.gonzalobalay.roombooking.application.service;

import com.gonzalobalay.roombooking.application.event.BookingCreated;
import com.gonzalobalay.roombooking.application.port.BookingRepository;
import com.gonzalobalay.roombooking.application.port.BookingSummary;
import com.gonzalobalay.roombooking.application.port.EventPublisher;
import com.gonzalobalay.roombooking.application.port.RoomRepository;
import com.gonzalobalay.roombooking.domain.Booking;
import com.gonzalobalay.roombooking.domain.Room;
import com.gonzalobalay.roombooking.domain.exception.BookingNotFoundException;
import com.gonzalobalay.roombooking.domain.exception.BookingOverlapException;
import com.gonzalobalay.roombooking.domain.exception.RoomNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTests {

    private static final UUID ROOM_ID = UUID.randomUUID();
    private static final Instant TEN = Instant.parse("2027-03-01T10:00:00Z");
    private static final Instant ELEVEN = Instant.parse("2027-03-01T11:00:00Z");
    private static final Room ROOM = new Room(ROOM_ID, "Room A", 4, Instant.parse("2026-01-01T00:00:00Z"), 0L);

    @Mock
    BookingRepository bookingRepository;
    @Mock
    RoomRepository roomRepository;
    @Mock
    EventPublisher eventPublisher;
    @Mock
    Clock clock;
    @InjectMocks
    BookingService bookingService;

    @Test
    void createsBookingWhenSlotIsFree() {
        Instant now = Instant.parse("2027-02-01T09:00:00Z");
        when(clock.instant()).thenReturn(now);
        when(roomRepository.findByIdForUpdate(ROOM_ID)).thenReturn(Optional.of(ROOM));
        when(bookingRepository.existsOverlapping(ROOM_ID, TEN, ELEVEN)).thenReturn(false);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BookingSummary summary = bookingService.createBookingOnce(ROOM_ID, TEN, ELEVEN, "alice@test");

        assertThat(summary.roomName()).isEqualTo("Room A");
        assertThat(summary.userName()).isEqualTo("alice@test");

        ArgumentCaptor<BookingCreated> event = ArgumentCaptor.forClass(BookingCreated.class);
        verify(eventPublisher).publish(event.capture());
        assertThat(event.getValue().bookingId()).isEqualTo(summary.id());
        assertThat(event.getValue().roomId()).isEqualTo(ROOM_ID);
        assertThat(event.getValue().startsAt()).isEqualTo(TEN);
        assertThat(event.getValue().endsAt()).isEqualTo(ELEVEN);
        assertThat(event.getValue().occurredAt()).isEqualTo(now);
        assertThat(event.getValue().eventType()).isEqualTo("BookingCreated");
    }

    @Test
    void rejectsOverlappingBookingWithoutSaving() {
        when(roomRepository.findByIdForUpdate(ROOM_ID)).thenReturn(Optional.of(ROOM));
        when(bookingRepository.existsOverlapping(ROOM_ID, TEN, ELEVEN)).thenReturn(true);

        assertThatThrownBy(() -> bookingService.createBookingOnce(ROOM_ID, TEN, ELEVEN, "alice@test"))
                .isInstanceOf(BookingOverlapException.class);
        verify(bookingRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void failsWhenRoomDoesNotExist() {
        when(roomRepository.findByIdForUpdate(ROOM_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.createBookingOnce(ROOM_ID, TEN, ELEVEN, "alice@test"))
                .isInstanceOf(RoomNotFoundException.class);
        verifyNoInteractions(bookingRepository, eventPublisher);
    }

    @Test
    void cancelsBooking() {
        UUID bookingId = UUID.randomUUID();
        Booking booking = new Booking(bookingId, ROOM_ID, TEN, ELEVEN, "alice@test");
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));

        bookingService.cancelBooking(bookingId);

        verify(bookingRepository).deleteById(bookingId);
    }

    @Test
    void rejectsCancellingABookingThatDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(bookingRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.cancelBooking(id))
                .isInstanceOf(BookingNotFoundException.class);
        verify(bookingRepository, never()).deleteById(any());
    }

    @Test
    void findByIdFailsWhenBookingDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(bookingRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.findById(id))
                .isInstanceOf(BookingNotFoundException.class);
    }

    @Test
    void findSummaryByIdFailsWhenBookingDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(bookingRepository.findSummaryById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.findSummaryById(id))
                .isInstanceOf(BookingNotFoundException.class);
    }
}