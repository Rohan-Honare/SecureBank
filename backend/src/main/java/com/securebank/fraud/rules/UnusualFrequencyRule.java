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
public class UnusualFrequencyRule implements FraudRule {
    @Override
    public String code() {
        return "UNUSUAL_FREQUENCY";
    }

    @Override
    public Optional<String> evaluate(FraudContext c, FraudRuleConfig config) {
        var after = c.requestedAt().minus(Duration.ofMinutes(config.getWindowMinutes()));
        long count = c.activity().transfersBetween(after, c.requestedAt());
        return count >= config.getThresholdCount()
                ? Optional.of("Unusual frequency: " + count + " transfers in " + config.getWindowMinutes() + " minutes")
                : Optional.empty();
    }
}
