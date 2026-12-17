package com.gonzalobalay.roombooking.infrastructure.out.persistence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;

@Component
public class OutboxCleanup {

    private static final Logger log = LoggerFactory.getLogger(OutboxCleanup.class);

    private final JpaOutboxEventRepository repository;
    private final Clock clock;
    private final Duration retention;

    public OutboxCleanup(JpaOutboxEventRepository repository, Clock clock,
                         @Value("${outbox.retention}") Duration retention) {
        this.repository = repository;
        this.clock = clock;
        this.retention = retention;
    }

    @Scheduled(cron = "${outbox.cleanup-cron}")
    @Transactional
    public void deleteOldEvents() {
        int deleted = repository.deletePublishedBefore(clock.instant().minus(retention));
        log.info("Outbox cleanup: {} events deleted", deleted);
    }
}