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

@Entity @Table(name = "audit_logs")
@Getter @Setter
public class AuditLog extends BaseEntity {
    private Long userId;
    private String action;
    private String entityType;
    private Long entityId;
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> details;
}
