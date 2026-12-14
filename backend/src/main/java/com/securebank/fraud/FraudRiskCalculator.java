package com.securebank.fraud;

import com.securebank.entity.RiskLevel;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class FraudRiskCalculator {

    public int score(List<FraudRuleEngine.Hit> hits) {
        return Math.min(100, hits.stream().mapToInt(FraudRuleEngine.Hit::points).sum());
    }

    public RiskLevel level(int score, int mediumMinScore, int highMinScore) {
        if (score >= highMinScore) return RiskLevel.HIGH;
        return score >= mediumMinScore ? RiskLevel.MEDIUM : RiskLevel.LOW;
    }
}
