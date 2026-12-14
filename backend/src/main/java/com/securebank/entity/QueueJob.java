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

@Entity @Table(name = "transaction_queue")
@Getter @Setter
public class QueueJob extends AuditedEntity {
    private Long transactionId;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private QueueStatus status = QueueStatus.PENDING;
    private int attempts;
    private Instant availableAt;
    @JdbcTypeCode(SqlTypes.CHAR) @Column(length = 36)
    private String claimToken;
    private Instant leaseUntil;
    private String lastError;
    private Long approvedBy;
}
