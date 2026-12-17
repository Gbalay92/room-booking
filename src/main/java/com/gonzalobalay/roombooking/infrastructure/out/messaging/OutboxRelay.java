package com.gonzalobalay.roombooking.infrastructure.out.messaging;

import com.gonzalobalay.roombooking.infrastructure.out.persistence.JpaOutboxEventRepository;
import com.gonzalobalay.roombooking.infrastructure.out.persistence.OutboxEventJpaEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.KafkaException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH_SIZE = 50;

    private final JpaOutboxEventRepository repository;
    private final KafkaEventPublisher publisher;
    private final Clock clock;

    public OutboxRelay(JpaOutboxEventRepository repository, KafkaEventPublisher publisher, Clock clock) {
        this.repository = repository;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void publishPending() {
        for (OutboxEventJpaEntity event : repository.lockPending(BATCH_SIZE)) {
            try {
                publisher.publish(event.getPartitionKey(), event.getPayload());
            } catch (KafkaException e) {
                log.warn("Outbox event {} not published, will retry: {}", event.getId(), e.getMessage());
                return;
            }
            event.markPublished(clock.instant());
            log.info("Published {} {}", event.getEventType(), event.getId());
        }
    }
}