package com.securebank.scheduler;

import com.securebank.queue.QueueJobService;
import com.securebank.repository.RefreshTokenRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Slf4j
@Component
public class MaintenanceScheduler {
    private final QueueJobService queue;
    private final RefreshTokenRepository tokens;
    private final Clock clock;

    public MaintenanceScheduler(QueueJobService queue, RefreshTokenRepository tokens, Clock clock) {
        this.queue = queue;
        this.tokens = tokens;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.queue.recovery-interval-ms:10000}")
    public void recoverStuckJobs() {
        int count = queue.recoverExpired();
        if (count > 0) log.info("Recovered {} expired queue jobs", count);
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void removeExpiredTokens() {
        tokens.deleteExpired(clock.instant());
    }
}
