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
public class LargeTransactionRule implements FraudRule {
    @Override
    public String code() {
        return "LARGE_TRANSACTION";
    }

    @Override
    public Optional<String> evaluate(FraudContext c, FraudRuleConfig config) {
        return c.amount().compareTo(config.getThresholdAmount()) > 0
                ? Optional.of("Amount " + c.amount() + " is above " + config.getThresholdAmount())
                : Optional.empty();
    }
}
