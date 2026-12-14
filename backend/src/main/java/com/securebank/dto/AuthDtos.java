package com.securebank.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

public final class AuthDtos {
    private AuthDtos() {}

    public static final String PASSWORD_RULE = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,64}$";
    public static final String PASSWORD_MESSAGE = "8 to 64 characters with upper, lower, number and symbol";

    public record Register(@NotBlank @Email @Size(max = 150) String email,
                           @NotBlank @Pattern(regexp = "\\d{10}", message = "must be 10 digits") String phone,
                           @NotBlank @Size(max = 120) String fullName,
                           @NotNull @Pattern(regexp = PASSWORD_RULE, message = PASSWORD_MESSAGE) String password) {}

    public record Login(@NotBlank String email, @NotBlank @Size(max = 64) String password) {}

    public record UserView(Long id, String email, String phone, String fullName, String address,
                           boolean active, List<String> roles, Instant createdAt) {}

    public record ProfileUpdate(@NotBlank @Size(max = 120) String fullName,
                                @NotBlank @Pattern(regexp = "\\d{10}", message = "must be 10 digits") String phone,
                                @Size(max = 255) String address) {}

    public record PasswordChange(@NotBlank String currentPassword,
                                 @NotNull @Pattern(regexp = PASSWORD_RULE, message = PASSWORD_MESSAGE) String newPassword) {}

    public record LoginRecord(boolean success, String ipAddress, String userAgent, Instant at) {}
}
