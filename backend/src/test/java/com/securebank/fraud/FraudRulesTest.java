package com.securebank.fraud;
`
import com.securebank.entity.*;
import com.securebank.fraud.rules.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FraudRulesTest {
    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");
    private static final Instant LONG_AGO = Instant.parse("2026-01-01T00:00:00Z");

    private final FraudRuleEngine engine = new FraudRuleEngine(List.of(new LargeTransactionRule(),
            new RapidTransactionRule(), new UnusualFrequencyRule(), new MultipleFailedRule(), new NewBeneficiaryRule(),
            new AccountStatusRule(), new InsufficientBalanceRule(), new MaxAmountRule(), new DailyLimitRule()));
    private final FraudRiskCalculator calculator = new FraudRiskCalculator();
    private final List<FraudRuleConfig> configs = List.of(
            config(1, "LARGE_TRANSACTION", RuleType.SCORED, 30, "50000", null, null),
            config(2, "RAPID_TRANSACTION", RuleType.SCORED, 25, null, 3, 5),
            config(3, "NEW_BENEFICIARY", RuleType.SCORED, 20, "10000", null, 1440),
            config(4, "MULTIPLE_FAILED", RuleType.SCORED, 15, null, 3, 30),
            config(5, "UNUSUAL_FREQUENCY", RuleType.SCORED, 10, null, 10, 1440),
            config(6, "ACCOUNT_STATUS", RuleType.HARD, 0, null, null, null),
            config(7, "INSUFFICIENT_BALANCE", RuleType.HARD, 0, null, null, null),
            config(8, "MAX_AMOUNT", RuleType.HARD, 0, "200000", null, null),
            config(9, "DAILY_LIMIT", RuleType.HARD, 0, "500000", null, null));

    @Test
    void cleanTransferScoresZero() {
        var context = context("1000", AccountStatus.ACTIVE, "5000", "0", LONG_AGO, 1, 0);
        assertTrue(engine.hardViolation(context, configs).isEmpty());
        assertEquals(0, calculator.score(engine.score(context, configs)));
    }

    @Test
    void scoreIsCappedAtOneHundred() {
        var context = context("60000", AccountStatus.ACTIVE, "90000", "0", NOW.minusSeconds(3600), 10, 3);
        assertEquals(5, engine.score(context, configs).size());
        assertEquals(100, calculator.score(engine.score(context, configs)));
    }

    @Test
    void thresholdItselfIsNotLarge() {
        var context = context("50000", AccountStatus.ACTIVE, "90000", "0", LONG_AGO, 1, 0);
        assertTrue(engine.score(context, configs).isEmpty());
    }

    @Test
    void riskLevelBoundaries() {
        assertEquals(RiskLevel.LOW, calculator.level(29, 30, 60));
        assertEquals(RiskLevel.MEDIUM, calculator.level(30, 30, 60));
        assertEquals(RiskLevel.MEDIUM, calculator.level(59, 30, 60));
        assertEquals(RiskLevel.HIGH, calculator.level(60, 30, 60));
    }

    @Test
    void hardRulesRejectTheTransfer() {
        assertEquals("ACCOUNT_STATUS", violation(context("1", AccountStatus.BLOCKED, "5", "0", LONG_AGO, 1, 0)));
        assertEquals("INSUFFICIENT_BALANCE", violation(context("10", AccountStatus.ACTIVE, "5", "0", LONG_AGO, 1, 0)));
        assertEquals("DAILY_LIMIT", violation(context("10", AccountStatus.ACTIVE, "50", "499995", LONG_AGO, 1, 0)));
    }

    @Test
    void balanceRuleCannotBeDisabled() {
        configs.get(6).setEnabled(false);
        assertEquals("INSUFFICIENT_BALANCE", violation(context("10", AccountStatus.ACTIVE, "5", "0", LONG_AGO, 1, 0)));
    }

    private String violation(FraudContext context) {
        return engine.hardViolation(context, configs).orElseThrow().code();
    }

    private static FraudContext context(String amount, AccountStatus source, String balance, String sentToday,
                                        Instant verifiedAt, long recent, long failed) {
        var activity = new FraudContext.Activity() {
            public long transfersBetween(Instant after, Instant until) { return recent; }
            public long failuresSince(Instant since) { return failed; }
        };
        return new FraudContext(new BigDecimal(amount), source, AccountStatus.ACTIVE, new BigDecimal(balance),
                new BigDecimal(sentToday), null, verifiedAt, NOW, activity);
    }

    private static FraudRuleConfig config(long id, String code, RuleType type, int weight, String amount,
                                          Integer count, Integer window) {
        FraudRuleConfig c = new FraudRuleConfig();
        c.setId(id);
        c.setCode(code);
        c.setName(code);
        c.setType(type);
        c.setWeight(weight);
        c.setThresholdAmount(amount == null ? null : new BigDecimal(amount));
        c.setThresholdCount(count);
        c.setWindowMinutes(window);
        return c;
    }
}
