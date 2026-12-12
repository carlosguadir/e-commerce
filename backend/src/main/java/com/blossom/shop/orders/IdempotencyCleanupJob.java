package com.blossom.shop.orders;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Component
@ConditionalOnProperty(
        prefix = "app",
        name = "scheduling-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class IdempotencyCleanupJob {

    private final IdempotencyKeyRepository repository;
    private final Clock clock;

    public IdempotencyCleanupJob(IdempotencyKeyRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT1H")
    @Transactional
    public void deleteExpiredKeys() {
        repository.deleteExpired(Instant.now(clock));
    }
}
