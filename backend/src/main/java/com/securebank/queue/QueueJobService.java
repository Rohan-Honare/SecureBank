package com.securebank.queue;

import com.securebank.config.AppProperties;
import com.securebank.entity.*;
import com.securebank.notification.NotificationService;
import com.securebank.repository.QueueJobRepository;
import com.securebank.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/** The durable half of the queue: every state change is committed to MySQL. */
@Service
@Transactional
public class QueueJobService {
    private final QueueJobRepository jobs;
    private final TransactionRepository transactions;
    private final NotificationService notifications;
    private final AppProperties props;
    private final Clock clock;

    public QueueJobService(QueueJobRepository jobs, TransactionRepository transactions,
                           NotificationService notifications, AppProperties props, Clock clock) {
        this.jobs = jobs;
        this.transactions = transactions;
        this.notifications = notifications;
        this.props = props;
        this.clock = clock;
    }

    public List<Claim> claim(int limit) {
        return jobs.lockDue(clock.instant(), limit).stream().map(job -> {
            job.setStatus(QueueStatus.CLAIMED);
            job.setClaimToken(UUID.randomUUID().toString());
            job.setLeaseUntil(clock.instant().plusSeconds(props.queue().leaseSeconds()));
            return new Claim(job.getId(), job.getClaimToken());
        }).toList();
    }

    /** False when the claim expired and someone else owns the job now. */
    public boolean start(Claim claim) {
        QueueJob job = jobs.lockById(claim.jobId()).orElse(null);
        if (job == null || job.getStatus() != QueueStatus.CLAIMED || !claim.token().equals(job.getClaimToken())) {
            return false;
        }
        job.setStatus(QueueStatus.PROCESSING);
        job.setAttempts(job.getAttempts() + 1);
        job.setLeaseUntil(clock.instant().plusSeconds(props.queue().leaseSeconds()));
        BankTransaction t = transactions.lockById(job.getTransactionId()).orElseThrow();
        if (t.getStatus() == TransactionStatus.PENDING) t.setStatus(TransactionStatus.PROCESSING);
        return true;
    }

    public void release(Claim claim) {
        jobs.lockById(claim.jobId())
                .filter(j -> j.getStatus() == QueueStatus.CLAIMED && claim.token().equals(j.getClaimToken()))
                .ifPresent(j -> reset(j, QueueStatus.PENDING));
    }

    public void fail(Claim claim, String error) {
        jobs.lockById(claim.jobId())
                .filter(j -> j.getStatus() == QueueStatus.PROCESSING && claim.token().equals(j.getClaimToken()))
                .ifPresent(j -> retryOrBury(j, error));
    }

    /** Picks up jobs whose worker died or whose application stopped. */
    public int recoverExpired() {
        List<QueueJob> expired = jobs.lockExpired(clock.instant());
        for (QueueJob job : expired) {
            if (job.getStatus() == QueueStatus.CLAIMED) reset(job, QueueStatus.PENDING);
            else retryOrBury(job, "LEASE_EXPIRED");
        }
        return expired.size();
    }

    public void requeue(QueueJob job, BankTransaction t, Long approvedBy) {
        t.setStatus(TransactionStatus.PENDING);
        job.setAttempts(0);
        job.setApprovedBy(approvedBy);
        job.setLastError(null);
        job.setAvailableAt(clock.instant());
        reset(job, QueueStatus.PENDING);
    }

    private void retryOrBury(QueueJob job, String error) {
        job.setLastError(error.length() > 500 ? error.substring(0, 500) : error);
        BankTransaction t = transactions.lockById(job.getTransactionId()).orElseThrow();
        if (job.getAttempts() >= props.queue().maxAttempts()) {
            reset(job, QueueStatus.DEAD);
            t.setStatus(TransactionStatus.FAILED);
            t.setFailureReason("PROCESSING_ERROR");
            notifications.send(t.getInitiatorId(), NotificationType.TRANSACTION_FAILED, "Transfer failed",
                    "Reference " + t.getReference() + " could not be processed. No money was moved.");
        } else {
            reset(job, QueueStatus.PENDING);
            job.setAvailableAt(clock.instant().plus(Duration.ofSeconds(job.getAttempts() <= 1 ? 5 : 30)));
            t.setStatus(TransactionStatus.PENDING);
        }
    }

    private void reset(QueueJob job, QueueStatus status) {
        job.setStatus(status);
        job.setClaimToken(null);
        job.setLeaseUntil(null);
    }
}
