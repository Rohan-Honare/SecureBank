package com.securebank.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Entity @Table(name = "fraud_rules")
@Getter @Setter
public class FraudRuleConfig extends AuditedEntity {
    private String code;
    private String name;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private RuleType type;
    private int weight;
    private BigDecimal thresholdAmount;
    private Integer thresholdCount;
    private Integer windowMinutes;
    private boolean enabled = true;
    @Version
    private long version;
}
