package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.dto.BankingDtos.*;
import com.securebank.entity.*;
import com.securebank.exception.*;
import com.securebank.fraud.FraudDetectionService;
import com.securebank.queue.QueueJobService;
import com.securebank.repository.*;
import com.securebank.util.References;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

@Service
public class TransferService {
    private final TransactionRepository transactions;
    private final BankAccountRepository accounts;
    private final BeneficiaryRepository beneficiaries;
    private final QueueJobRepository jobs;
    private final FraudAlertRepository alerts;
    private final UserRepository users;
    private final QueueJobService queue;
    private final FraudDetectionService fraud;
    private final TransactionQueryService queries;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    private final TransactionTemplate tx;
    private final Clock clock;

    public TransferService(TransactionRepository transactions, BankAccountRepository accounts,
                           BeneficiaryRepository beneficiaries, QueueJobRepository jobs, FraudAlertRepository alerts,
                           UserRepository users, QueueJobService queue, FraudDetectionService fraud,
                           TransactionQueryService queries, PasswordEncoder encoder, AuditService audit,
                           PlatformTransactionManager manager, Clock clock) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.beneficiaries = beneficiaries;
        this.jobs = jobs;
        this.alerts = alerts;
        this.users = users;
        this.queue = queue;
        this.fraud = fraud;
        this.queries = queries;
        this.encoder = encoder;
        this.audit = audit;
        this.tx = new TransactionTemplate(manager);
        this.clock = clock;
    }

    /** Stores the transaction and its queue job together. A worker moves the money later. */
    public TransactionView submit(Long userId, String idempotencyKey, TransferRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
            throw new InvalidTransactionException("Idempotency-Key header (1 to 64 characters) is required");
        }
        String hash = References.sha256(request.sourceAccountId() + "|" + request.beneficiaryId() + "|"
                + request.amount().stripTrailingZeros().toPlainString() + "|"
                + Objects.toString(request.description(), ""));
        var existing = transactions.findByInitiatorIdAndIdempotencyKey(userId, idempotencyKey);
        if (existing.isPresent()) return replay(userId, existing.get(), hash);
        try {
            BankTransaction created = tx.execute(s -> create(userId, idempotencyKey, hash, request));
            return queries.view(userId, created);
        } catch (DataIntegrityViolationException race) {
            // Two requests with the same key arrived together; the unique index let only one through.
            var winner = transactions.findByInitiatorIdAndIdempotencyKey(userId, idempotencyKey)
                    .orElseThrow(() -> race);
            return replay(userId, winner, hash);
        } catch (ApiException rejected) {
            audit.recordFailure(userId, "TRANSFER_REJECTED", "TRANSFER_REQUEST", Map.of("reason", rejected.code()));
            throw rejected;
        }
    }

    private TransactionView replay(Long userId, BankTransaction existing, String hash) {
        if (!existing.getRequestHash().equals(hash)) {
            throw new DuplicateTransactionException("This Idempotency-Key was used for a different request");
        }
        return queries.view(userId, existing);
    }

    private BankTransaction create(Long userId, String key, String hash, TransferRequest request) {
        BankAccount source = accounts.findById(request.sourceAccountId())
                .filter(a -> a.getUserId().equals(userId))
                .orElseThrow(() -> new AccountNotFoundException("Source account not found"));
        Beneficiary beneficiary = beneficiaries.findByIdAndUserId(request.beneficiaryId(), userId)
                .filter(b -> b.getStatus() == BeneficiaryStatus.VERIFIED)
                .orElseThrow(() -> new InvalidTransactionException("Choose a verified beneficiary"));
        BankAccount destination = accounts.findById(beneficiary.getAccountId())
                .orElseThrow(() -> new AccountNotFoundException("Destination account not found"));
        if (source.getId().equals(destination.getId())) {
            throw new InvalidTransactionException("Source and destination must differ");
        }
        BigDecimal amount = request.amount().setScale(2);
        Instant now = clock.instant();
        fraud.hardViolation(fraud.context(userId, source, destination, amount, now)).ifPresent(v -> {
            throw switch (v.code()) {
                case "INSUFFICIENT_BALANCE" -> new InsufficientBalanceException(v.message());
                case "ACCOUNT_STATUS" -> new InvalidTransactionException(v.message());
                default -> new FraudDetectedException(v.message());
            };
        });

        BankTransaction t = new BankTransaction();
        t.setReference(References.transaction());
        t.setInitiatorId(userId);
        t.setType(TransactionType.TRANSFER);
        t.setSourceId(source.getId());
        t.setDestinationId(destination.getId());
        t.setAmount(amount);
        t.setDescription(request.description());
        t.setIdempotencyKey(key);
        t.setRequestHash(hash);
        transactions.saveAndFlush(t);

        QueueJob job = new QueueJob();
        job.setTransactionId(t.getId());
        job.setAvailableAt(now);
        jobs.save(job);
        audit.record(userId, "FUND_TRANSFER_REQUESTED", "TRANSACTION", t.getId(), Map.of("reference", t.getReference()));
        return t;
    }

    /** Step-up verification for MEDIUM risk when the policy is CUSTOMER_VERIFY. */
    public TransactionView verify(Long userId, String reference, String password) {
        BankTransaction result = tx.execute(s -> {
            User user = users.findById(userId).orElseThrow();
            if (!encoder.matches(password, user.getPasswordHash())) {
                throw new InvalidTransactionException("Password is incorrect");
            }
            Long id = transactions.findByReference(reference)
                    .filter(t -> t.getInitiatorId().equals(userId))
                    .map(BankTransaction::getId)
                    .orElseThrow(() -> ApiException.notFound("Transaction"));
            QueueJob job = jobs.lockByTransactionId(id).orElseThrow(() -> ApiException.notFound("Job"));
            BankTransaction t = transactions.lockById(id).orElseThrow();
            if (t.getStatus() != TransactionStatus.FLAGGED || alerts.existsByTransactionId(id)) {
                throw ApiException.conflict("This transfer is not waiting for your verification");
            }
            queue.requeue(job, t, null);
            audit.record(userId, "TRANSFER_VERIFIED", "TRANSACTION", id, null);
            return t;
        });
        return queries.view(userId, result);
    }
}
