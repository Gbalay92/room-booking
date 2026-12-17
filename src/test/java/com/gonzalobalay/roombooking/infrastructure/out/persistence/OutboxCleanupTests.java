package com.gonzalobalay.roombooking.infrastructure.out.persistence;

import com.gonzalobalay.roombooking.TestcontainersConfiguration;
import com.gonzalobalay.roombooking.infrastructure.out.persistence.JpaOutboxEventRepository;
import com.gonzalobalay.roombooking.infrastructure.out.persistence.OutboxCleanup;
import com.gonzalobalay.roombooking.infrastructure.out.persistence.OutboxEventJpaEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE;

@DataJpaTest
@AutoConfigureTestDatabase(replace = NONE)
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class OutboxCleanupTests {

    private static final Instant NOW = Instant.parse("2027-02-01T03:00:00Z");

    @Autowired
    JpaOutboxEventRepository repository;

    @Test
    void deletesOnlyEventsPublishedBeforeTheRetentionPeriod() {
        UUID old = save(NOW.minus(Duration.ofDays(8)));
        UUID recent = save(NOW.minus(Duration.ofDays(6)));
        UUID pending = save(null);
        OutboxCleanup cleanup = new OutboxCleanup(repository, Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofDays(7));

        cleanup.deleteOldEvents();

        assertThat(repository.findAll()).extracting(OutboxEventJpaEntity::getId)
                .contains(recent, pending)
                .doesNotContain(old);
    }

    private UUID save(Instant publishedAt) {
        OutboxEventJpaEntity event = new OutboxEventJpaEntity(UUID.randomUUID(), "Booking", UUID.randomUUID(),
                "room-1", "BookingCreated", "{}", NOW.minus(Duration.ofDays(30)));
        if (publishedAt != null) {
            event.markPublished(publishedAt);
        }
        return repository.save(event).getId();
    }
}