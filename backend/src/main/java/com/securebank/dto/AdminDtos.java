package com.securebank.dto;

import com.securebank.entity.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public final class AdminDtos {
    private AdminDtos() {}

    public record CreateStaff(@NotBlank @Email String email,
                              @NotBlank @Pattern(regexp = "\\d{10}", message = "must be 10 digits") String phone,
                              @NotBlank @Size(max = 120) String fullName,
                              @NotNull @Pattern(regexp = AuthDtos.PASSWORD_RULE, message = AuthDtos.PASSWORD_MESSAGE) String password,
                              @NotNull RoleName role) {}

    public record ActiveChange(@NotNull Boolean active) {}

    public record RoleChange(@NotNull RoleName role) {}

    public record LimitChange(@DecimalMin("1.00") @Digits(integer = 12, fraction = 2) BigDecimal dailyLimit) {}

    public record AccountStatusChange(@NotNull AccountStatus status) {}

    public record RuleUpdate(@Min(0) @Max(100) int weight,
                             @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal thresholdAmount,
                             @Min(1) Integer thresholdCount,
                             @Min(1) @Max(10080) Integer windowMinutes,
                             boolean enabled) {}

    public record Settings(@Min(1) @Max(100) int mediumMinScore,
                           @Min(1) @Max(100) int highMinScore,
                           @NotNull @Pattern(regexp = "MANUAL_REVIEW|CUSTOMER_VERIFY") String mediumPolicy) {}

    public record Announcement(@NotBlank @Size(max = 150) String title, @NotBlank @Size(max = 500) String message) {}

    public record AuditView(Long id, Long userId, String userName, String action, String entityType, Long entityId,
                            Map<String, Object> details, Instant at) {}

    public record RuleView(Long id, String code, String name, RuleType type, int weight, BigDecimal thresholdAmount,
                           Integer thresholdCount, Integer windowMinutes, boolean enabled) {}
}
