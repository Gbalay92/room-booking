package com.gonzalobalay.roombooking.infrastructure.out.messaging;

import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class KafkaEventPublisher {

    static final String TOPIC = "booking-events";

    private final KafkaTemplate<String, String> kafkaTemplate;

    public KafkaEventPublisher(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /** Returns only when the broker has acknowledged the record. */
    public void publish(String key, String payload) {
        try {
            kafkaTemplate.send(TOPIC, key, payload).get(15, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaException("Interrupted while publishing", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new KafkaException("Event not acknowledged", e);
        }
    }
}