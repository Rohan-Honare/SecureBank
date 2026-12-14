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

@Entity @Table(name = "bank_accounts")
@Getter @Setter
public class BankAccount extends AuditedEntity {
    @JdbcTypeCode(SqlTypes.CHAR) @Column(length = 12)
    private String accountNumber;
    private Long userId;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private AccountType type;
    private BigDecimal balance = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private AccountStatus status = AccountStatus.ACTIVE;
    @Version
    private long version;
}
