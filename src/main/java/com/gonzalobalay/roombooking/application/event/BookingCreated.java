package com.gonzalobalay.roombooking.application.event;

import com.gonzalobalay.roombooking.domain.Booking;

import java.time.Instant;
import java.util.UUID;

public record BookingCreated(
        UUID eventId, String eventType, Instant occurredAt, int schemaVersion,
        UUID bookingId, UUID roomId, Instant startsAt, Instant endsAt
) implements BookingEvent {

    public static BookingCreated from(Booking booking, Instant now) {
        return new BookingCreated(UUID.randomUUID(), "BookingCreated", now, 1,
                booking.id(), booking.roomId(), booking.startsAt(), booking.endsAt());
    }
}