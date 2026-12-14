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

@Entity @Table(name = "transactions")
@Getter @Setter
public class BankTransaction extends AuditedEntity {
    private String reference;
    private Long initiatorId;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private TransactionType type;
    private Long sourceId;
    private Long destinationId;
    private BigDecimal amount;
    private String description;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private TransactionStatus status = TransactionStatus.PENDING;
    private Integer riskScore;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private RiskLevel riskLevel;
    private String idempotencyKey;
    @JdbcTypeCode(SqlTypes.CHAR) @Column(length = 64)
    private String requestHash;
    private String failureReason;
    private Instant executedAt;
    @Version
    private long version;
}
