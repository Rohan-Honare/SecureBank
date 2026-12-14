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

@Entity @Table(name = "login_history")
@Getter @Setter
public class LoginHistory extends BaseEntity {
    private Long userId;
    private String email;
    private boolean success;
    private String ipAddress;
    private String userAgent;
}
