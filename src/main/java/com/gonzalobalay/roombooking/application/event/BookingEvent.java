package com.gonzalobalay.roombooking.application.event;

import java.time.Instant;
import java.util.UUID;

public sealed interface BookingEvent permits BookingCreated {
    UUID eventId();
    String eventType();
    Instant occurredAt();
    int schemaVersion();
    UUID bookingId();
    UUID roomId();
}
