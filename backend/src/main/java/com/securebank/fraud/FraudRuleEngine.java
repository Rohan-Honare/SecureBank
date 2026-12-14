package com.securebank.fraud;

import com.securebank.entity.FraudRuleConfig;
import com.securebank.entity.RuleType;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class FraudRuleEngine {
    /** Integrity rules that no configuration can switch off. */
    public static final Set<String> ALWAYS_ON = Set.of("ACCOUNT_STATUS", "INSUFFICIENT_BALANCE");

    public record Violation(String code, String message) {}
    public record Hit(Long ruleId, String code, String name, int points, String detail) {}

    private final Map<String, FraudRule> rules;

    public FraudRuleEngine(List<FraudRule> rules) {
        this.rules = rules.stream().collect(Collectors.toMap(FraudRule::code, Function.identity()));
    }

    public Optional<Violation> hardViolation(FraudContext context, List<FraudRuleConfig> configs) {
        return active(configs, RuleType.HARD)
                .flatMap(c -> rules.get(c.getCode()).evaluate(context, c)
                        .map(m -> new Violation(c.getCode(), m)).stream())
                .findFirst();
    }

    public List<Hit> score(FraudContext context, List<FraudRuleConfig> configs) {
        return active(configs, RuleType.SCORED)
                .flatMap(c -> rules.get(c.getCode()).evaluate(context, c)
                        .map(detail -> new Hit(c.getId(), c.getCode(), c.getName(), c.getWeight(), detail)).stream())
                .toList();
    }

    private java.util.stream.Stream<FraudRuleConfig> active(List<FraudRuleConfig> configs, RuleType type) {
        return configs.stream()
                .filter(c -> c.getType() == type)
                .filter(c -> c.isEnabled() || ALWAYS_ON.contains(c.getCode()))
                .filter(c -> rules.containsKey(c.getCode()))
                .sorted(Comparator.comparing(FraudRuleConfig::getId));
    }
}
