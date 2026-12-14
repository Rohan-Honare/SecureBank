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

@Entity @Table(name = "fraud_rule_hits")
@Getter @Setter
public class FraudRuleHit extends BaseEntity {
    private Long transactionId;
    private Long ruleId;
    private int points;
    private String detail;
}
