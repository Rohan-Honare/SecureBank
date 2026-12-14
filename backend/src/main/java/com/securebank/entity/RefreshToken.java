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

@Entity @Table(name = "refresh_tokens")
@Getter @Setter
public class RefreshToken extends BaseEntity {
    private Long userId;
    @JdbcTypeCode(SqlTypes.CHAR) @Column(length = 64)
    private String tokenHash;
    private Instant expiresAt;
    private Instant revokedAt;
}
