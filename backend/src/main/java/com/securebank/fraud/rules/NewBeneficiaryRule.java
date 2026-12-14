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
public class NewBeneficiaryRule implements FraudRule {
    @Override
    public String code() {
        return "NEW_BENEFICIARY";
    }

    @Override
    public Optional<String> evaluate(FraudContext c, FraudRuleConfig config) {
        var cutoff = c.requestedAt().minus(Duration.ofMinutes(config.getWindowMinutes()));
        boolean recent = c.beneficiaryVerifiedAt() == null || c.beneficiaryVerifiedAt().isAfter(cutoff);
        return recent && c.amount().compareTo(config.getThresholdAmount()) > 0
                ? Optional.of("Large amount to a recently added beneficiary")
                : Optional.empty();
    }
}
