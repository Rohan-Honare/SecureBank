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
public class InsufficientBalanceRule implements FraudRule {
    @Override
    public String code() {
        return "INSUFFICIENT_BALANCE";
    }

    @Override
    public Optional<String> evaluate(FraudContext c, FraudRuleConfig config) {
        return c.sourceBalance().compareTo(c.amount()) < 0
                ? Optional.of("Insufficient balance")
                : Optional.empty();
    }
}
