package com.gonzalobalay.roombooking.infrastructure.out.messaging;

import com.gonzalobalay.roombooking.application.event.BookingEvent;
import com.gonzalobalay.roombooking.application.port.EventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class KafkaEventPublisher implements EventPublisher {

    static final String TOPIC = "booking-events";
    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaTemplate<String, BookingEvent> kafkaTemplate;

    public KafkaEventPublisher(KafkaTemplate<String, BookingEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publish(BookingEvent event) {
        kafkaTemplate.send(TOPIC, event.roomId().toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish {} {}", event.eventType(), event.eventId(), ex);
                    } else {
                        log.info("Published {} room={} partition={} offset={}", event.eventType(), event.roomId(),
                                result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
                    }
                });
    }
}