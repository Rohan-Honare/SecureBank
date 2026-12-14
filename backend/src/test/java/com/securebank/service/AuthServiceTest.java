package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.config.AppProperties;
import com.securebank.dto.AuthDtos.*;
import com.securebank.entity.*;
import com.securebank.exception.ApiException;
import com.securebank.repository.*;
import com.securebank.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UserRepository users;
    @Mock UserService userService;
    @Mock RefreshTokenRepository tokens;
    @Mock LoginHistoryRepository logins;
    @Mock PasswordEncoder encoder;
    @Mock JwtService jwt;
    @Mock AuditService audit;

    private AuthService auth;

    @BeforeEach
    void setUp() {
        var props = new AppProperties(new AppProperties.Security(
                new AppProperties.Jwt("x".repeat(40), Duration.ofMinutes(15), Duration.ofDays(7)),
                true, 10, 30, List.of()), new AppProperties.Queue(false, 1, 1, 500, 60, 3));
        auth = new AuthService(users, userService, tokens, logins, encoder, jwt, audit, props, Clock.systemUTC());
    }

    @Test
    void registrationAlwaysCreatesACustomer() {
        User user = new User();
        user.setId(7L);
        when(userService.create("a@b.test", "9999999999", "A B", "Secret@123", RoleName.CUSTOMER)).thenReturn(user);
        when(jwt.createAccessToken(user)).thenReturn("access");

        var session = auth.register(new Register("a@b.test", "9999999999", "A B", "Secret@123"));

        assertEquals("access", session.accessToken());
        verify(tokens).save(any(RefreshToken.class));
    }

    @Test
    void wrongPasswordIsRejectedAndRecorded() {
        User user = new User();
        user.setPasswordHash("hash");
        when(users.findByEmailIgnoreCase("a@b.test")).thenReturn(Optional.of(user));
        when(encoder.matches("bad", "hash")).thenReturn(false);

        assertThrows(ApiException.class, () -> auth.login(new Login("a@b.test", "bad"), "127.0.0.1", "test"));

        var history = ArgumentCaptor.forClass(LoginHistory.class);
        verify(logins).save(history.capture());
        assertFalse(history.getValue().isSuccess());
        verifyNoInteractions(tokens);
    }
}
