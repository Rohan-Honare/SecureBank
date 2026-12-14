package com.securebank.queue;

import com.securebank.config.AppProperties;
import com.securebank.entity.*;
import com.securebank.notification.NotificationService;
import com.securebank.repository.QueueJobRepository;
import com.securebank.repository.TransactionRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QueueJobServiceTest {
    private final QueueJobRepository jobs = mock(QueueJobRepository.class);
    private final TransactionRepository transactions = mock(TransactionRepository.class);
    private final QueueJobService service = new QueueJobService(jobs, transactions, mock(NotificationService.class),
            new AppProperties(null, new AppProperties.Queue(true, 4, 100, 500, 60, 3)), Clock.systemUTC());

    @Test
    void failureIsRetried() {
        var fixture = processing(1);
        service.fail(new Claim(1L, "token"), "boom");
        assertEquals(QueueStatus.PENDING, fixture.job().getStatus());
        assertEquals(TransactionStatus.PENDING, fixture.tx().getStatus());
    }

    @Test
    void thirdFailureGivesUp() {
        var fixture = processing(3);
        service.fail(new Claim(1L, "token"), "boom");
        assertEquals(QueueStatus.DEAD, fixture.job().getStatus());
        assertEquals(TransactionStatus.FAILED, fixture.tx().getStatus());
    }

    @Test
    void staleWorkerCannotStartAJob() {
        processing(1);
        assertFalse(service.start(new Claim(1L, "old-token")));
    }

    private record Fixture(QueueJob job, BankTransaction tx) {}

    private Fixture processing(int attempts) {
        QueueJob job = new QueueJob();
        job.setTransactionId(2L);
        job.setStatus(QueueStatus.PROCESSING);
        job.setClaimToken("token");
        job.setAttempts(attempts);
        BankTransaction tx = new BankTransaction();
        tx.setStatus(TransactionStatus.PROCESSING);
        when(jobs.lockById(1L)).thenReturn(Optional.of(job));
        when(transactions.lockById(2L)).thenReturn(Optional.of(tx));
        return new Fixture(job, tx);
    }
}
