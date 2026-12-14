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

@Entity @Table(name = "beneficiaries")
@Getter @Setter
public class Beneficiary extends AuditedEntity {
    private Long userId;
    private Long accountId;
    private String nickname;
    private String holderName;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private BeneficiaryStatus status = BeneficiaryStatus.PENDING_VERIFICATION;
    private Instant verifiedAt;
}
