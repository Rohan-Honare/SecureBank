package com.securebank.dto;

import com.securebank.entity.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;

public final class BankingDtos {
    private BankingDtos() {}

    public record OpenAccount(@NotNull AccountType type) {}

    public record AccountView(Long id, String accountNumber, AccountType type, BigDecimal balance,
                              AccountStatus status, Instant createdAt, String ownerName) {}

    public record StatementLine(String reference, String description, Direction direction, BigDecimal amount,
                                BigDecimal balanceAfter, Instant at) {}

    public record AddBeneficiary(@NotBlank @Pattern(regexp = "\\d{12}", message = "must be 12 digits") String accountNumber,
                                 @NotBlank @Size(max = 120) String holderName,
                                 @NotBlank @Size(max = 60) String nickname) {}

    public record UpdateBeneficiary(@NotBlank @Size(max = 60) String nickname) {}

    public record PasswordConfirm(@NotBlank @Size(max = 64) String password) {}

    public record BeneficiaryView(Long id, String nickname, String holderName, String accountNumber,
                                  BeneficiaryStatus status, boolean recentlyAdded, Instant createdAt) {}

    public record TransferRequest(@NotNull Long sourceAccountId,
                                  @NotNull Long beneficiaryId,
                                  @NotNull @DecimalMin("1.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                                  @Size(max = 255) String description) {}

    public record TellerRequest(@NotNull @DecimalMin("1.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                                @Size(max = 255) String description) {}

    public record TransactionView(String reference, TransactionType type, TransactionStatus status, BigDecimal amount,
                                  String description, String fromAccount, String toAccount, String direction,
                                  RiskLevel riskLevel, String failureReason, boolean needsVerification,
                                  Instant createdAt, Instant executedAt) {}
}
