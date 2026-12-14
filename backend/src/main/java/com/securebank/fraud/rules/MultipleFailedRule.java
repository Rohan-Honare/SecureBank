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
public class MultipleFailedRule implements FraudRule {
    @Override
    public String code() {
        return "MULTIPLE_FAILED";
    }

    @Override
    public Optional<String> evaluate(FraudContext c, FraudRuleConfig config) {
        var since = c.requestedAt().minus(Duration.ofMinutes(config.getWindowMinutes()));
        long count = c.activity().failuresSince(since);
        return count >= config.getThresholdCount()
                ? Optional.of(count + " failed attempts in " + config.getWindowMinutes() + " minutes")
                : Optional.empty();
    }
}
