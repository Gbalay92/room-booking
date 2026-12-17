package com.gonzalobalay.roombooking.infrastructure.out.persistence;

import com.gonzalobalay.roombooking.application.event.BookingEvent;
import com.gonzalobalay.roombooking.application.port.EventPublisher;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OutboxEventPublisher implements EventPublisher {

    private final JpaOutboxEventRepository repository;
    private final JsonMapper jsonMapper;

    OutboxEventPublisher(JpaOutboxEventRepository repository, JsonMapper jsonMapper) {
        this.repository = repository;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void publish(BookingEvent event) {
        repository.save(new OutboxEventJpaEntity(
                event.eventId(), "Booking", event.bookingId(), event.roomId().toString(),
                event.eventType(), jsonMapper.writeValueAsString(event), event.occurredAt()));
    }
}