package com.securebank.dto;

import com.securebank.entity.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class FraudDtos {
    private FraudDtos() {}

    public record Hit(String code, String name, int points, String detail) {}

    public record AlertSummary(Long id, String reference, String customerName, BigDecimal amount, int riskScore,
                               RiskLevel riskLevel, AlertStatus status, List<String> rules, Instant createdAt) {}

    public record History(InvestigationAction action, AlertStatus fromStatus, AlertStatus toStatus,
                          String note, String analyst, Instant at) {}

    public record CustomerInfo(Long id, String fullName, String email, String phone, Instant customerSince) {}

    public record AlertDetail(AlertSummary alert, CustomerInfo customer, BankingDtos.TransactionView transaction,
                              BigDecimal sourceBalance, AccountStatus sourceStatus, List<Hit> hits,
                              List<History> history) {}

    public record StatusChange(@NotNull AlertStatus status, @Size(max = 1000) String note) {}

    public record Note(@NotBlank @Size(max = 1000) String note) {}

    public record Decision(@Size(max = 1000) String note) {}
}
