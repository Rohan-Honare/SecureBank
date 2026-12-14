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

@MappedSuperclass
@Getter @Setter
public abstract class AuditedEntity extends BaseEntity {
    @UpdateTimestamp
    private Instant updatedAt;
}
