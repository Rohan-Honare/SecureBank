package com.securebank.fraud.rules;

import com.securebank.entity.AccountStatus;
import com.securebank.entity.FraudRuleConfig;
import com.securebank.fraud.FraudContext;
import com.securebank.fraud.FraudRule;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

@Component
public class DailyLimitRule implements FraudRule {
    @Override
    public String code() {
        return "DAILY_LIMIT";
    }

    @Override
    public Optional<String> evaluate(FraudContext c, FraudRuleConfig config) {
        BigDecimal limit = c.customDailyLimit() != null ? c.customDailyLimit() : config.getThresholdAmount();
        return c.sentToday().add(c.amount()).compareTo(limit) > 0
                ? Optional.of("Daily transfer limit of " + limit + " would be exceeded")
                : Optional.empty();
    }
}
