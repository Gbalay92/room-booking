package com.gonzalobalay.roombooking.infrastructure.out.messaging;

import com.gonzalobalay.roombooking.infrastructure.out.persistence.JpaOutboxEventRepository;
import com.gonzalobalay.roombooking.infrastructure.out.persistence.OutboxEventJpaEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.KafkaException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxRelayTests {

    private static final Instant NOW = Instant.parse("2027-02-01T09:00:00Z");

    @Mock
    JpaOutboxEventRepository repository;
    @Mock
    KafkaEventPublisher publisher;

    OutboxRelay relay;

    @BeforeEach
    void setUp() {
        relay = new OutboxRelay(repository, publisher, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void marksEachEventAfterPublishingItInOrder() {
        OutboxEventJpaEntity first = event("first");
        OutboxEventJpaEntity second = event("second");
        when(repository.lockPending(anyInt())).thenReturn(List.of(first, second));

        relay.publishPending();

        var inOrder = inOrder(publisher);
        inOrder.verify(publisher).publish("room-1", "first");
        inOrder.verify(publisher).publish("room-1", "second");
        assertThat(first.getPublishedAt()).isEqualTo(NOW);
        assertThat(second.getPublishedAt()).isEqualTo(NOW);
    }

    @Test
    void stopsAtTheFirstFailureAndKeepsTheRestPending() {
        OutboxEventJpaEntity published = event("published");
        OutboxEventJpaEntity failing = event("failing");
        OutboxEventJpaEntity waiting = event("waiting");
        when(repository.lockPending(anyInt())).thenReturn(List.of(published, failing, waiting));
        doNothing().when(publisher).publish("room-1", "published");
        doThrow(new KafkaException("Kafka is down")).when(publisher).publish("room-1", "failing");

        relay.publishPending();

        assertThat(published.getPublishedAt()).isEqualTo(NOW);
        assertThat(failing.getPublishedAt()).isNull();
        assertThat(waiting.getPublishedAt()).isNull();
        verify(publisher, never()).publish("room-1", "waiting");
    }

    private static OutboxEventJpaEntity event(String payload) {
        return new OutboxEventJpaEntity(UUID.randomUUID(), "Booking", UUID.randomUUID(), "room-1",
                "BookingCreated", payload, NOW);
    }
}