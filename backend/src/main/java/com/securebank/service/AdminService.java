package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.dto.AdminDtos.*;
import com.securebank.dto.AuthDtos.UserView;
import com.securebank.dto.BankingDtos.*;
import com.securebank.dto.PageResponse;
import com.securebank.entity.*;
import com.securebank.exception.*;
import com.securebank.fraud.FraudRuleEngine;
import com.securebank.notification.NotificationService;
import com.securebank.repository.*;
import com.securebank.util.References;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class AdminService {
    private final UserRepository users;
    private final UserService userService;
    private final BankAccountRepository accounts;
    private final TransactionRepository transactions;
    private final FraudRuleRepository rules;
    private final AuditLogRepository audits;
    private final RefreshTokenRepository tokens;
    private final LedgerService ledger;
    private final SettingsService settings;
    private final NotificationService notifications;
    private final TransactionQueryService queries;
    private final AuditService audit;
    private final Clock clock;

    public AdminService(UserRepository users, UserService userService, BankAccountRepository accounts,
                        TransactionRepository transactions, FraudRuleRepository rules, AuditLogRepository audits,
                        RefreshTokenRepository tokens, LedgerService ledger, SettingsService settings,
                        NotificationService notifications, TransactionQueryService queries, AuditService audit,
                        Clock clock) {
        this.users = users;
        this.userService = userService;
        this.accounts = accounts;
        this.transactions = transactions;
        this.rules = rules;
        this.audits = audits;
        this.tokens = tokens;
        this.ledger = ledger;
        this.settings = settings;
        this.notifications = notifications;
        this.queries = queries;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserView> users(int page, int size) {
        var result = users.findAll(PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100), Sort.by("id")));
        return PageResponse.of(result, result.getContent().stream().map(UserService::view).toList());
    }

    public UserView createStaff(Long adminId, CreateStaff r) {
        if (r.role() == RoleName.CUSTOMER) throw ApiException.conflict("Customers register themselves");
        User user = userService.create(r.email(), r.phone(), r.fullName(), r.password(), r.role());
        audit.record(adminId, "STAFF_CREATED", "USER", user.getId(), Map.of("role", r.role().name()));
        return UserService.view(user);
    }

    public UserView setActive(Long adminId, Long userId, boolean active) {
        if (adminId.equals(userId)) throw ApiException.conflict("You cannot change your own status");
        User user = userService.get(userId);
        user.setActive(active);
        if (!active) {
            user.setTokenVersion(user.getTokenVersion() + 1);
            tokens.revokeAll(userId, clock.instant());
        }
        audit.record(adminId, active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "USER", userId, null);
        return UserService.view(user);
    }

    /** One role per user keeps duties separate: an admin can never also approve fraud alerts. */
    public UserView changeRole(Long adminId, Long userId, RoleName role) {
        if (adminId.equals(userId)) throw ApiException.conflict("You cannot change your own role");
        User user = userService.get(userId);
        if (role != RoleName.CUSTOMER && accounts.countByUserIdAndStatusNot(userId, AccountStatus.CLOSED) > 0) {
            throw ApiException.conflict("Close the customer's accounts before assigning a staff role");
        }
        user.getRoles().clear();
        user.getRoles().add(userService.role(role));
        user.setTokenVersion(user.getTokenVersion() + 1);
        tokens.revokeAll(userId, clock.instant());
        if (role == RoleName.CUSTOMER) userService.ensureLimitRow(userId);
        audit.record(adminId, "ROLE_CHANGED", "USER", userId, Map.of("role", role.name()));
        return UserService.view(user);
    }

    public void setDailyLimit(Long adminId, Long userId, BigDecimal limit) {
        User user = userService.get(userId);
        if (!user.hasRole(RoleName.CUSTOMER)) throw ApiException.conflict("Only customers have a transfer limit");
        userService.ensureLimitRow(userId).setDailyLimit(limit);
        audit.record(adminId, "DAILY_LIMIT_CHANGED", "USER", userId,
                Map.of("dailyLimit", limit == null ? "default" : limit.toPlainString()));
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountView> accounts(int page, int size) {
        var result = accounts.findAll(PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100), Sort.by("id")));
        Map<Long, String> names = users.findAllById(result.map(BankAccount::getUserId).getContent()).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));
        return PageResponse.of(result, result.getContent().stream()
                .map(a -> AccountService.view(a, names.get(a.getUserId()))).toList());
    }

    public void setAccountStatus(Long adminId, Long accountId, AccountStatus next) {
        BankAccount account = lock(accountId);
        AccountStatus from = account.getStatus();
        if (from == next) return;
        if (from == AccountStatus.CLOSED) throw ApiException.conflict("A closed account cannot be reopened");
        if (next == AccountStatus.CLOSED && account.getBalance().signum() != 0) {
            throw ApiException.conflict("Withdraw or transfer the balance before closing");
        }
        account.setStatus(next);
        notifications.send(account.getUserId(), NotificationType.ACCOUNT_STATUS, "Account " + next.name().toLowerCase(),
                "Account " + References.maskAccount(account.getAccountNumber()) + " is now " + next);
        audit.record(adminId, "ACCOUNT_STATUS_CHANGED", "ACCOUNT", accountId,
                Map.of("from", from.name(), "to", next.name()));
    }

    public TransactionView teller(Long adminId, String key, Long accountId, TransactionType type, TellerRequest r) {
        if (key == null || key.isBlank() || key.length() > 64) {
            throw new InvalidTransactionException("Idempotency-Key header (1 to 64 characters) is required");
        }
        BigDecimal amount = r.amount().setScale(2);
        String hash = References.sha256(type + "|" + accountId + "|" + amount);
        BankAccount account = lock(accountId);
        var existing = transactions.findByInitiatorIdAndIdempotencyKey(adminId, key);
        if (existing.isPresent()) {
            if (!existing.get().getRequestHash().equals(hash)) {
                throw new DuplicateTransactionException("This Idempotency-Key was used for a different request");
            }
            return queries.view(null, existing.get());
        }
        if (account.getStatus() != AccountStatus.ACTIVE) throw new InvalidTransactionException("The account is not active");
        boolean deposit = type == TransactionType.DEPOSIT;
        BankTransaction t = new BankTransaction();
        t.setReference(References.transaction());
        t.setInitiatorId(adminId);
        t.setType(type);
        t.setSourceId(deposit ? null : accountId);
        t.setDestinationId(deposit ? accountId : null);
        t.setAmount(amount);
        t.setDescription(r.description());
        t.setStatus(TransactionStatus.SUCCESS);
        t.setExecutedAt(clock.instant());
        t.setIdempotencyKey(key);
        t.setRequestHash(hash);
        transactions.save(t);
        if (deposit) ledger.credit(account, amount, t.getId());
        else ledger.debit(account, amount, t.getId());
        notifications.send(account.getUserId(), NotificationType.TRANSACTION_SUCCESS,
                deposit ? "Deposit received" : "Cash withdrawal", "INR " + amount + ". Reference " + t.getReference());
        audit.record(adminId, type.name(), "TRANSACTION", t.getId(), Map.of("account", accountId));
        return queries.view(null, t);
    }

    @Transactional(readOnly = true)
    public List<RuleView> rules() {
        return rules.findAll(Sort.by("id")).stream().map(AdminService::view).toList();
    }

    public RuleView updateRule(Long adminId, Long id, RuleUpdate u) {
        FraudRuleConfig rule = rules.findById(id).orElseThrow(() -> ApiException.notFound("Rule"));
        if (FraudRuleEngine.ALWAYS_ON.contains(rule.getCode())) {
            throw ApiException.conflict("This integrity rule cannot be changed");
        }
        if ((rule.getThresholdAmount() != null && u.thresholdAmount() == null)
                || (rule.getThresholdCount() != null && u.thresholdCount() == null)
                || (rule.getWindowMinutes() != null && u.windowMinutes() == null)) {
            throw new InvalidTransactionException("Every threshold used by this rule needs a value");
        }
        rule.setWeight(rule.getType() == RuleType.SCORED ? u.weight() : 0);
        if (rule.getThresholdAmount() != null) rule.setThresholdAmount(u.thresholdAmount());
        if (rule.getThresholdCount() != null) rule.setThresholdCount(u.thresholdCount());
        if (rule.getWindowMinutes() != null) rule.setWindowMinutes(u.windowMinutes());
        rule.setEnabled(u.enabled());
        audit.record(adminId, "FRAUD_RULE_UPDATED", "FRAUD_RULE", id, Map.of("code", rule.getCode(),
                "weight", rule.getWeight(), "enabled", rule.isEnabled()));
        return view(rule);
    }

    public void updateSettings(Long adminId, Settings s) {
        if (s.mediumMinScore() >= s.highMinScore()) {
            throw new InvalidTransactionException("The medium threshold must be below the high threshold");
        }
        settings.put(SettingsService.MEDIUM_SCORE, String.valueOf(s.mediumMinScore()), adminId);
        settings.put(SettingsService.HIGH_SCORE, String.valueOf(s.highMinScore()), adminId);
        settings.put(SettingsService.MEDIUM_POLICY, s.mediumPolicy(), adminId);
        audit.record(adminId, "RISK_SETTINGS_UPDATED", "SETTINGS", null,
                Map.of("medium", s.mediumMinScore(), "high", s.highMinScore(), "policy", s.mediumPolicy()));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditView> auditLogs(String action, int page, int size) {
        var result = audits.findByActionContainingIgnoreCase(action == null ? "" : action,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100), Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        Map<Long, String> names = users.findAllById(result.getContent().stream().map(AuditLog::getUserId)
                        .filter(Objects::nonNull).toList())
                .stream().collect(Collectors.toMap(User::getId, User::getFullName));
        return PageResponse.of(result, result.getContent().stream()
                .map(a -> new AuditView(a.getId(), a.getUserId(), names.get(a.getUserId()), a.getAction(),
                        a.getEntityType(), a.getEntityId(), a.getDetails(), a.getCreatedAt()))
                .toList());
    }

    public int announce(Long adminId, Announcement a) {
        int count = notifications.sendToRole(RoleName.CUSTOMER, NotificationType.ANNOUNCEMENT, a.title(), a.message());
        audit.record(adminId, "ANNOUNCEMENT_SENT", "NOTIFICATION", null, Map.of("recipients", count));
        return count;
    }

    private BankAccount lock(Long id) {
        return accounts.lockById(id).orElseThrow(() -> new AccountNotFoundException("Account not found"));
    }

    private static RuleView view(FraudRuleConfig r) {
        return new RuleView(r.getId(), r.getCode(), r.getName(), r.getType(), r.getWeight(), r.getThresholdAmount(),
                r.getThresholdCount(), r.getWindowMinutes(), r.isEnabled());
    }
}
