package com.securebank.fraud;

import com.securebank.entity.FraudRuleConfig;

import java.util.Optional;

public interface FraudRule {
    String code();

    /** Returns an explanation when the rule is triggered, otherwise empty. */
    Optional<String> evaluate(FraudContext context, FraudRuleConfig config);
}
