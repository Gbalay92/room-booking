package com.gonzalobalay.roombooking.infrastructure.out.messaging;

import com.gonzalobalay.roombooking.TestcontainersConfiguration;
import com.gonzalobalay.roombooking.infrastructure.out.persistence.JpaOutboxEventRepository;
import com.gonzalobalay.roombooking.infrastructure.out.persistence.OutboxEventJpaEntity;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class OutboxRelayKafkaTests {

    @Autowired
    JpaOutboxEventRepository repository;
    @Autowired
    KafkaContainer kafka;

    @Test
    void pendingEventReachesKafkaAndIsMarkedAsPublished() {
        UUID eventId = UUID.randomUUID();
        String roomId = UUID.randomUUID().toString();
        repository.save(new OutboxEventJpaEntity(eventId, "Booking", UUID.randomUUID(), roomId,
                "BookingCreated", "{\"eventId\":\"" + eventId + "\"}", Instant.now()));

        // Nobody calls the relay: @Scheduled must pick the event up
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(repository.findById(eventId).orElseThrow().getPublishedAt()).isNotNull());

        List<ConsumerRecord<String, String>> received = new ArrayList<>();
        try (var consumer = new KafkaConsumer<>(
                Map.<String, Object>of("bootstrap.servers", kafka.getBootstrapServers(),
                        "group.id", "relay-test-" + eventId,
                        "auto.offset.reset", "earliest"),
                new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(KafkaEventPublisher.TOPIC));
            await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
                consumer.poll(Duration.ofMillis(200)).forEach(received::add);
                assertThat(received).filteredOn(r -> roomId.equals(r.key()))
                        .singleElement()
                        .satisfies(r -> assertThat(r.value()).startsWith("{").contains(eventId.toString()));
            });
        }
    }
}