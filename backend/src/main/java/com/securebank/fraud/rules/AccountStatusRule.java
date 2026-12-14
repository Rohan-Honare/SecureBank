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
public class AccountStatusRule implements FraudRule {
    @Override
    public String code() {
        return "ACCOUNT_STATUS";
    }

    @Override
    public Optional<String> evaluate(FraudContext c, FraudRuleConfig config) {
        return c.sourceStatus() == AccountStatus.ACTIVE && c.destinationStatus() == AccountStatus.ACTIVE
                ? Optional.empty()
                : Optional.of("Both accounts must be active");
    }
}
