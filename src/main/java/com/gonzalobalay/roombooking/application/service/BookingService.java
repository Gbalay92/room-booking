package com.gonzalobalay.roombooking.application.service;

import com.gonzalobalay.roombooking.application.event.BookingCreated;
import com.gonzalobalay.roombooking.application.port.*;
import com.gonzalobalay.roombooking.domain.Booking;
import com.gonzalobalay.roombooking.domain.Room;
import com.gonzalobalay.roombooking.domain.exception.BookingNotFoundException;
import com.gonzalobalay.roombooking.domain.exception.BookingOverlapException;
import com.gonzalobalay.roombooking.domain.exception.RoomNotFoundException;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;


@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final RoomRepository roomRepository;
    private final EventPublisher eventPublisher;
    private final Clock clock;

    public BookingService(BookingRepository bookingRepository, RoomRepository roomRepository, EventPublisher eventPublisher, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.roomRepository = roomRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @bookingAuthorization.isOwner(#id, authentication.name)")
    public void cancelBooking(UUID id) {
        Booking booking = bookingRepository.findById(id).orElseThrow(() -> new BookingNotFoundException(id));
        bookingRepository.deleteById(booking.id());
    }

    @Transactional(readOnly = true)
    public Booking findById(UUID id) {
        return bookingRepository.findById(id).orElseThrow(() -> new BookingNotFoundException(id));
    }

    @Transactional(readOnly = true)
    @PostAuthorize("hasRole('ADMIN') or returnObject.userName() == authentication.name")
    public BookingSummary findSummaryById(UUID id) {
        return bookingRepository.findSummaryById(id).orElseThrow(() -> new BookingNotFoundException(id));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public PageResult<BookingSummary> findAllBookingSummaries(int page, int size) {
        return bookingRepository.findAll(page, size);
    }

    @Transactional(readOnly = true)
    public PageResult<BookingSummary> findBookingSummariesByUser(String userName, int page, int size) {
        return bookingRepository.findAllByUserName(userName, page, size);
    }


    @Transactional
    public BookingSummary createBookingOnce(UUID roomId, Instant startsAt, Instant endsAt, String   userName) {
        Room room = roomRepository.findByIdForUpdate(roomId).orElseThrow(() -> new RoomNotFoundException(roomId));
        if (bookingRepository.existsOverlapping(roomId, startsAt, endsAt)) {
            throw new BookingOverlapException(roomId);
        }
        Booking saved = bookingRepository.save(
                new Booking(UUID.randomUUID(), roomId, startsAt, endsAt, userName));
        eventPublisher.publish(BookingCreated.from(saved, clock.instant()));
        return new BookingSummary(saved.id(), saved.roomId(), room.name(),
                saved.startsAt(), saved.endsAt(), saved.userName());
    }
}
