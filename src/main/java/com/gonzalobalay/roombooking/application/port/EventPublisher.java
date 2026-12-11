package com.gonzalobalay.roombooking.application.port;

import com.gonzalobalay.roombooking.application.event.BookingEvent;

public interface EventPublisher {
    void publish(BookingEvent event);
}