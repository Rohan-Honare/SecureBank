package com.securebank.transaction;

import com.securebank.audit.AuditService;
import com.securebank.entity.*;
import com.securebank.fraud.FraudAlertService;
import com.securebank.fraud.FraudDetectionService;
import com.securebank.notification.NotificationService;
import com.securebank.repository.*;
import com.securebank.service.LedgerService;
import com.securebank.service.SettingsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;
import java.util.stream.Stream;

@Service
public class TransactionProcessor {
    private final QueueJobRepository jobs;
    private final TransactionRepository transactions;
    private final CustomerLimitRepository limits;
    private final BankAccountRepository accounts;
    private final FraudRuleHitRepository hits;
    private final FraudDetectionService fraud;
    private final FraudAlertService alerts;
    private final LedgerService ledger;
    private final SettingsService settings;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Clock clock;

    public TransactionProcessor(QueueJobRepository jobs, TransactionRepository transactions,
                                CustomerLimitRepository limits, BankAccountRepository accounts,
                                FraudRuleHitRepository hits, FraudDetectionService fraud, FraudAlertService alerts,
                                LedgerService ledger, SettingsService settings, NotificationService notifications,
                                AuditService audit, Clock clock) {
        this.jobs = jobs;
        this.transactions = transactions;
        this.limits = limits;
        this.accounts = accounts;
        this.hits = hits;
        this.fraud = fraud;
        this.alerts = alerts;
        this.ledger = ledger;
        this.settings = settings;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Debit, credit, ledger, status and job completion commit together or not at all.
     * Lock order everywhere: job, transaction, customer limit, accounts by ascending id.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void process(Long jobId, String claimToken) {
        QueueJob job = jobs.lockById(jobId).orElseThrow();
        if (job.getStatus() != QueueStatus.PROCESSING || !claimToken.equals(job.getClaimToken())) return;
        BankTransaction t = transactions.lockById(job.getTransactionId()).orElseThrow();
        if (t.getStatus() == TransactionStatus.PENDING || t.getStatus() == TransactionStatus.PROCESSING) {
            decide(t);
        }
        job.setStatus(QueueStatus.COMPLETED);
        job.setClaimToken(null);
        job.setLeaseUntil(null);
    }

    private void decide(BankTransaction t) {
        limits.lockByUserId(t.getInitiatorId());
        Map<Long, BankAccount> locked = Stream.of(t.getSourceId(), t.getDestinationId()).sorted()
                .map(id -> accounts.lockById(id).orElseThrow())
                .collect(java.util.stream.Collectors.toMap(BankAccount::getId, a -> a));
        BankAccount source = locked.get(t.getSourceId());
        BankAccount destination = locked.get(t.getDestinationId());

        var context = fraud.context(t.getInitiatorId(), source, destination, t.getAmount(), t.getCreatedAt());
        var violation = fraud.hardViolation(context);
        if (violation.isPresent()) {
            fail(t, violation.get().code());
            return;
        }
        // A score already on the record means a person cleared it (analyst or step-up verification).
        if (t.getRiskScore() == null) {
            var assessment = fraud.assess(context);
            t.setRiskScore(assessment.score());
            t.setRiskLevel(assessment.level());
            for (var hit : assessment.hits()) {
                FraudRuleHit row = new FraudRuleHit();
                row.setTransactionId(t.getId());
                row.setRuleId(hit.ruleId());
                row.setPoints(hit.points());
                row.setDetail(hit.detail());
                hits.save(row);
            }
            if (assessment.level() != RiskLevel.LOW) {
                flag(t);
                return;
            }
        }
        execute(t, source, destination);
    }

    private void execute(BankTransaction t, BankAccount source, BankAccount destination) {
        ledger.debit(source, t.getAmount(), t.getId());
        ledger.credit(destination, t.getAmount(), t.getId());
        t.setStatus(TransactionStatus.SUCCESS);
        t.setExecutedAt(clock.instant());
        notifications.send(source.getUserId(), NotificationType.TRANSACTION_SUCCESS, "Transfer successful",
                "INR " + t.getAmount() + " was sent. Reference " + t.getReference());
        if (!destination.getUserId().equals(source.getUserId())) {
            notifications.send(destination.getUserId(), NotificationType.TRANSACTION_SUCCESS, "Money received",
                    "INR " + t.getAmount() + " was received. Reference " + t.getReference());
        }
        audit.record(t.getInitiatorId(), "FUND_TRANSFER", "TRANSACTION", t.getId(), Map.of("reference", t.getReference()));
    }

    private void flag(BankTransaction t) {
        t.setStatus(TransactionStatus.FLAGGED);
        boolean selfVerify = t.getRiskLevel() == RiskLevel.MEDIUM
                && settings.risk().mediumPolicy().equals("CUSTOMER_VERIFY");
        if (!selfVerify) alerts.open(t);
        notifications.send(t.getInitiatorId(), NotificationType.FRAUD_ALERT,
                selfVerify ? "Verify your transfer" : "Transfer under review",
                "INR " + t.getAmount() + " is on hold. No money has left your account. Reference " + t.getReference());
        audit.record(t.getInitiatorId(), "FRAUD_ALERT", "TRANSACTION", t.getId(), Map.of("score", t.getRiskScore()));
    }

    private void fail(BankTransaction t, String reason) {
        t.setStatus(TransactionStatus.FAILED);
        t.setFailureReason(reason);
        notifications.send(t.getInitiatorId(), NotificationType.TRANSACTION_FAILED, "Transfer failed",
                "INR " + t.getAmount() + " was not sent. Reference " + t.getReference());
        audit.record(t.getInitiatorId(), "TRANSFER_FAILED", "TRANSACTION", t.getId(), Map.of("reason", reason));
    }
}
