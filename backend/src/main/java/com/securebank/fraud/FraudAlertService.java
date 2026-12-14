package com.securebank.fraud;

import com.securebank.audit.AuditService;
import com.securebank.dto.FraudDtos.*;
import com.securebank.dto.PageResponse;
import com.securebank.entity.*;
import com.securebank.exception.ApiException;
import com.securebank.exception.FraudDetectedException;
import com.securebank.notification.NotificationService;
import com.securebank.queue.QueueJobService;
import com.securebank.repository.*;
import com.securebank.service.TransactionQueryService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class FraudAlertService {
    private static final Set<AlertStatus> OPEN = Set.of(AlertStatus.NEW, AlertStatus.UNDER_REVIEW, AlertStatus.ESCALATED);

    private final FraudAlertRepository alerts;
    private final FraudInvestigationRepository investigations;
    private final FraudRuleHitRepository hits;
    private final FraudRuleRepository rules;
    private final TransactionRepository transactions;
    private final BankAccountRepository accounts;
    private final UserRepository users;
    private final QueueJobRepository jobs;
    private final QueueJobService queue;
    private final TransactionQueryService queries;
    private final FraudDetectionService detection;
    private final NotificationService notifications;
    private final AuditService audit;

    public FraudAlertService(FraudAlertRepository alerts, FraudInvestigationRepository investigations,
                             FraudRuleHitRepository hits, FraudRuleRepository rules,
                             TransactionRepository transactions, BankAccountRepository accounts, UserRepository users,
                             QueueJobRepository jobs, QueueJobService queue, TransactionQueryService queries,
                             FraudDetectionService detection, NotificationService notifications, AuditService audit) {
        this.alerts = alerts;
        this.investigations = investigations;
        this.hits = hits;
        this.rules = rules;
        this.transactions = transactions;
        this.accounts = accounts;
        this.users = users;
        this.jobs = jobs;
        this.queue = queue;
        this.queries = queries;
        this.detection = detection;
        this.notifications = notifications;
        this.audit = audit;
    }

    public void open(BankTransaction t) {
        FraudAlert alert = new FraudAlert();
        alert.setTransactionId(t.getId());
        alert.setRiskScore(t.getRiskScore());
        alert.setRiskLevel(t.getRiskLevel());
        alerts.save(alert);
        notifications.sendToRole(RoleName.FRAUD_ANALYST, NotificationType.FRAUD_ALERT,
                "New " + t.getRiskLevel() + " risk alert", t.getReference() + " scored " + t.getRiskScore());
    }

    @Transactional(readOnly = true)
    public PageResponse<AlertSummary> search(AlertStatus status, RiskLevel level, int page, int size) {
        Specification<FraudAlert> spec = (root, query, cb) -> cb.and(
                status == null ? cb.conjunction() : cb.equal(root.get("status"), status),
                level == null ? cb.conjunction() : cb.equal(root.get("riskLevel"), level));
        var result = alerts.findAll(spec, PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        return PageResponse.of(result, summaries(result.getContent()));
    }

    @Transactional(readOnly = true)
    public AlertDetail detail(Long id) {
        FraudAlert alert = alerts.findById(id).orElseThrow(() -> ApiException.notFound("Alert"));
        BankTransaction t = transactions.findById(alert.getTransactionId()).orElseThrow();
        User customer = users.findById(t.getInitiatorId()).orElseThrow();
        BankAccount source = accounts.findById(t.getSourceId()).orElseThrow();
        Map<Long, FraudRuleConfig> ruleById = rules.findAll().stream()
                .collect(Collectors.toMap(FraudRuleConfig::getId, Function.identity()));
        var hitViews = hits.findByTransactionIdIn(List.of(t.getId())).stream()
                .map(h -> new Hit(ruleById.get(h.getRuleId()).getCode(), ruleById.get(h.getRuleId()).getName(),
                        h.getPoints(), h.getDetail()))
                .toList();
        var history = investigations.findByAlertIdOrderByCreatedAtAscIdAsc(id).stream()
                .map(i -> new History(i.getAction(), i.getFromStatus(), i.getToStatus(), i.getNote(),
                        users.findById(i.getAnalystId()).map(User::getFullName).orElse("Unknown"), i.getCreatedAt()))
                .toList();
        return new AlertDetail(summaries(List.of(alert)).getFirst(),
                new CustomerInfo(customer.getId(), customer.getFullName(), customer.getEmail(), customer.getPhone(),
                        customer.getCreatedAt()),
                queries.view(null, t), source.getBalance(), source.getStatus(), hitViews, history);
    }

    public void changeStatus(Long analystId, Long id, AlertStatus next, String note) {
        if (next != AlertStatus.UNDER_REVIEW && next != AlertStatus.ESCALATED) {
            throw ApiException.conflict("Use approve or reject to close an alert");
        }
        FraudAlert alert = lockOpen(id);
        AlertStatus from = alert.getStatus();
        if (from == next) throw ApiException.conflict("The alert already has this status");
        alert.setStatus(next);
        alert.setAssignedTo(analystId);
        log(alert, analystId, next == AlertStatus.ESCALATED ? InvestigationAction.ESCALATE
                : InvestigationAction.STATUS_CHANGE, from, note);
    }

    public void addNote(Long analystId, Long id, String note) {
        FraudAlert alert = alerts.lockById(id).orElseThrow(() -> ApiException.notFound("Alert"));
        log(alert, analystId, InvestigationAction.NOTE, alert.getStatus(), note);
    }

    public void approve(Long analystId, Long id, String note) {
        Decision d = lockForDecision(id);
        BankAccount source = accounts.findById(d.t().getSourceId()).orElseThrow();
        BankAccount destination = accounts.findById(d.t().getDestinationId()).orElseThrow();
        // Early revalidation gives the analyst a clear error; the worker checks again under row locks.
        detection.hardViolation(detection.context(d.t().getInitiatorId(), source, destination,
                d.t().getAmount(), d.t().getCreatedAt())).ifPresent(v -> {
            throw new FraudDetectedException("Cannot approve: " + v.message());
        });
        close(d, analystId, AlertStatus.APPROVED, InvestigationAction.APPROVE, note);
        queue.requeue(d.job(), d.t(), analystId);
        audit.record(analystId, "FRAUD_APPROVED", "FRAUD_ALERT", id, Map.of("transaction", d.t().getId()));
    }

    public void reject(Long analystId, Long id, String note) {
        Decision d = lockForDecision(id);
        close(d, analystId, AlertStatus.REJECTED, InvestigationAction.REJECT, note);
        d.t().setStatus(TransactionStatus.FAILED);
        d.t().setFailureReason("REJECTED_BY_ANALYST");
        notifications.send(d.t().getInitiatorId(), NotificationType.TRANSACTION_FAILED, "Transfer rejected",
                "INR " + d.t().getAmount() + " was not sent. Reference " + d.t().getReference());
        audit.record(analystId, "FRAUD_REJECTED", "FRAUD_ALERT", id, Map.of("transaction", d.t().getId()));
    }

    private record Decision(QueueJob job, BankTransaction t, FraudAlert alert) {}

    /** Same lock order as the worker (job, then transaction), so the two cannot deadlock. */
    private Decision lockForDecision(Long alertId) {
        Long txId = alerts.transactionIdOf(alertId).orElseThrow(() -> ApiException.notFound("Alert"));
        QueueJob job = jobs.lockByTransactionId(txId).orElseThrow(() -> ApiException.notFound("Job"));
        BankTransaction t = transactions.lockById(txId).orElseThrow();
        FraudAlert alert = lockOpen(alertId);
        if (t.getStatus() != TransactionStatus.FLAGGED) {
            throw ApiException.conflict("The transaction is no longer on hold");
        }
        return new Decision(job, t, alert);
    }

    private FraudAlert lockOpen(Long id) {
        FraudAlert alert = alerts.lockById(id).orElseThrow(() -> ApiException.notFound("Alert"));
        if (!OPEN.contains(alert.getStatus())) throw ApiException.conflict("This alert has already been decided");
        return alert;
    }

    private void close(Decision d, Long analystId, AlertStatus to, InvestigationAction action, String note) {
        AlertStatus from = d.alert().getStatus();
        d.alert().setStatus(to);
        d.alert().setAssignedTo(analystId);
        log(d.alert(), analystId, action, from, note);
    }

    private void log(FraudAlert alert, Long analystId, InvestigationAction action, AlertStatus from, String note) {
        FraudInvestigation i = new FraudInvestigation();
        i.setAlertId(alert.getId());
        i.setAnalystId(analystId);
        i.setAction(action);
        i.setFromStatus(from);
        i.setToStatus(alert.getStatus());
        i.setNote(note);
        investigations.save(i);
    }

    private List<AlertSummary> summaries(List<FraudAlert> list) {
        Map<Long, BankTransaction> txById = transactions.findAllById(list.stream().map(FraudAlert::getTransactionId).toList())
                .stream().collect(Collectors.toMap(BankTransaction::getId, Function.identity()));
        Map<Long, String> names = users.findAllById(txById.values().stream().map(BankTransaction::getInitiatorId).toList())
                .stream().collect(Collectors.toMap(User::getId, User::getFullName));
        Map<Long, String> ruleCodes = rules.findAll().stream()
                .collect(Collectors.toMap(FraudRuleConfig::getId, FraudRuleConfig::getCode));
        Map<Long, List<String>> hitCodes = hits.findByTransactionIdIn(txById.keySet()).stream()
                .collect(Collectors.groupingBy(FraudRuleHit::getTransactionId,
                        Collectors.mapping(h -> ruleCodes.get(h.getRuleId()), Collectors.toList())));
        return list.stream().map(a -> {
            BankTransaction t = txById.get(a.getTransactionId());
            return new AlertSummary(a.getId(), t.getReference(), names.get(t.getInitiatorId()), t.getAmount(),
                    a.getRiskScore(), a.getRiskLevel(), a.getStatus(), hitCodes.getOrDefault(t.getId(), List.of()),
                    a.getCreatedAt());
        }).toList();
    }
}
