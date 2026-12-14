package com.securebank.service;

import com.securebank.dto.BankingDtos.TransactionView;
import com.securebank.dto.PageResponse;
import com.securebank.entity.*;
import com.securebank.exception.ApiException;
import com.securebank.repository.*;
import com.securebank.util.BusinessTime;
import com.securebank.util.CsvWriter;
import com.securebank.util.References;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class TransactionQueryService {
    private static final Set<String> SORTABLE = Set.of("createdAt", "amount", "status");
    private static final int EXPORT_LIMIT = 5000;

    public record Filter(String q, TransactionType type, TransactionStatus status, LocalDate from, LocalDate to) {}

    private final TransactionRepository transactions;
    private final BankAccountRepository accounts;
    private final FraudAlertRepository alerts;

    public TransactionQueryService(TransactionRepository transactions, BankAccountRepository accounts,
                                   FraudAlertRepository alerts) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.alerts = alerts;
    }

    /** viewerId null means staff: all transactions. */
    public PageResponse<TransactionView> search(Long viewerId, Filter filter, int page, int size, String sort) {
        var result = transactions.findAll(spec(viewerId, filter),
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100), order(sort)));
        return PageResponse.of(result, views(viewerId, result.getContent()));
    }

    public TransactionView byReference(Long viewerId, String reference) {
        var spec = spec(viewerId, new Filter(null, null, null, null, null))
                .and((root, query, cb) -> cb.equal(root.get("reference"), reference));
        BankTransaction tx = transactions.findOne(spec).orElseThrow(() -> ApiException.notFound("Transaction"));
        return views(viewerId, List.of(tx)).getFirst();
    }

    public TransactionView view(Long viewerId, BankTransaction tx) {
        return views(viewerId, List.of(tx)).getFirst();
    }

    public String csv(Long viewerId, Filter filter) {
        var list = transactions.findAll(spec(viewerId, filter), PageRequest.of(0, EXPORT_LIMIT, order(null)));
        var rows = views(viewerId, list.getContent()).stream()
                .map(v -> Arrays.<Object>asList(v.createdAt(), v.reference(), v.type(), v.status(), v.direction(),
                        v.amount(), v.fromAccount(), v.toAccount(), v.description()))
                .toList();
        return CsvWriter.write(List.of("Date (UTC)", "Reference", "Type", "Status", "Direction", "Amount",
                "From", "To", "Description"), rows);
    }

    private List<TransactionView> views(Long viewerId, List<BankTransaction> list) {
        Set<Long> ids = new HashSet<>();
        list.forEach(t -> {
            if (t.getSourceId() != null) ids.add(t.getSourceId());
            if (t.getDestinationId() != null) ids.add(t.getDestinationId());
        });
        Map<Long, BankAccount> byId = new HashMap<>();
        accounts.findAllById(ids).forEach(a -> byId.put(a.getId(), a));
        return list.stream().map(t -> {
            BankAccount from = t.getSourceId() == null ? null : byId.get(t.getSourceId());
            BankAccount to = t.getDestinationId() == null ? null : byId.get(t.getDestinationId());
            boolean mineFrom = viewerId != null && from != null && from.getUserId().equals(viewerId);
            boolean mineTo = viewerId != null && to != null && to.getUserId().equals(viewerId);
            String direction = viewerId == null ? null : mineFrom && mineTo ? "SELF" : mineFrom ? "OUT" : "IN";
            boolean verify = mineFrom && t.getStatus() == TransactionStatus.FLAGGED
                    && t.getRiskLevel() == RiskLevel.MEDIUM && !alerts.existsByTransactionId(t.getId());
            boolean hideRisk = viewerId != null && !mineFrom;
            return new TransactionView(t.getReference(), t.getType(), t.getStatus(), t.getAmount(), t.getDescription(),
                    from == null ? null : References.maskAccount(from.getAccountNumber()),
                    to == null ? null : References.maskAccount(to.getAccountNumber()),
                    direction, hideRisk ? null : t.getRiskLevel(), t.getFailureReason(), verify,
                    t.getCreatedAt(), t.getExecutedAt());
        }).toList();
    }

    private Specification<BankTransaction> spec(Long viewerId, Filter f) {
        List<Long> mine = viewerId == null ? List.of()
                : accounts.findByUserIdOrderById(viewerId).stream().map(BankAccount::getId).toList();
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (viewerId != null) {
                if (mine.isEmpty()) return cb.disjunction();
                // A receiver sees a transfer only once the money has arrived.
                all.add(cb.or(root.get("sourceId").in(mine),
                        cb.and(root.get("destinationId").in(mine),
                                cb.equal(root.get("status"), TransactionStatus.SUCCESS))));
            }
            if (f.q() != null && !f.q().isBlank()) {
                String like = "%" + f.q().trim().toLowerCase() + "%";
                all.add(cb.or(cb.like(cb.lower(root.get("reference")), like),
                        cb.like(cb.lower(root.get("description")), like)));
            }
            if (f.type() != null) all.add(cb.equal(root.get("type"), f.type()));
            if (f.status() != null) all.add(cb.equal(root.get("status"), f.status()));
            if (f.from() != null) all.add(cb.greaterThanOrEqualTo(root.get("createdAt"), BusinessTime.startOf(f.from())));
            if (f.to() != null) all.add(cb.lessThan(root.get("createdAt"), BusinessTime.startOf(f.to().plusDays(1))));
            return cb.and(all.toArray(Predicate[]::new));
        };
    }

    /** sort = "field,asc|desc" from a fixed list of fields. */
    private Sort order(String sort) {
        String[] parts = sort == null ? new String[0] : sort.split(",");
        String field = parts.length > 0 && SORTABLE.contains(parts[0]) ? parts[0] : "createdAt";
        var direction = parts.length > 1 && parts[1].equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, field).and(Sort.by(Sort.Direction.DESC, "id"));
    }
}
