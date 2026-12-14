package com.securebank.fraud;

import com.securebank.entity.*;
import com.securebank.repository.*;
import com.securebank.service.SettingsService;
import com.securebank.util.BusinessTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Decides. It never moves money and never changes a transaction. */
@Service
@Transactional
public class FraudDetectionService {
    public record Assessment(int score, RiskLevel level, List<FraudRuleEngine.Hit> hits) {}

    private final FraudRuleRepository ruleRepository;
    private final FraudRuleEngine engine;
    private final FraudRiskCalculator calculator;
    private final TransactionRepository transactions;
    private final AuditLogRepository audits;
    private final BeneficiaryRepository beneficiaries;
    private final CustomerLimitRepository limits;
    private final SettingsService settings;
    private final Clock clock;

    public FraudDetectionService(FraudRuleRepository ruleRepository, FraudRuleEngine engine,
                                 FraudRiskCalculator calculator, TransactionRepository transactions,
                                 AuditLogRepository audits, BeneficiaryRepository beneficiaries,
                                 CustomerLimitRepository limits, SettingsService settings, Clock clock) {
        this.ruleRepository = ruleRepository;
        this.engine = engine;
        this.calculator = calculator;
        this.transactions = transactions;
        this.audits = audits;
        this.beneficiaries = beneficiaries;
        this.limits = limits;
        this.settings = settings;
        this.clock = clock;
    }

    public FraudContext context(Long userId, BankAccount source, BankAccount destination,
                                BigDecimal amount, Instant requestedAt) {
        Instant verifiedAt = beneficiaries.findByUserIdAndAccountId(userId, destination.getId())
                .map(Beneficiary::getVerifiedAt).orElse(null);
        BigDecimal customLimit = limits.findById(userId).map(CustomerLimit::getDailyLimit).orElse(null);
        BigDecimal sentToday = transactions.sentSince(userId, BusinessTime.startOfToday(clock.instant()));
        FraudContext.Activity activity = new FraudContext.Activity() {
            @Override
            public long transfersBetween(Instant after, Instant until) {
                return transactions.countTransfers(userId, after, until);
            }

            @Override
            public long failuresSince(Instant since) {
                return transactions.countFailed(userId, since)
                        + audits.countByUserIdAndActionAndCreatedAtAfter(userId, "TRANSFER_REJECTED", since);
            }
        };
        return new FraudContext(amount, source.getStatus(), destination.getStatus(), source.getBalance(),
                sentToday, customLimit, verifiedAt, requestedAt, activity);
    }

    public Optional<FraudRuleEngine.Violation> hardViolation(FraudContext context) {
        return engine.hardViolation(context, ruleRepository.findAll());
    }

    public Assessment assess(FraudContext context) {
        var hits = engine.score(context, ruleRepository.findAll());
        int score = calculator.score(hits);
        var risk = settings.risk();
        return new Assessment(score, calculator.level(score, risk.mediumMinScore(), risk.highMinScore()), hits);
    }
}
