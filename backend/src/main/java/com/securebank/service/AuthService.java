package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.config.AppProperties;
import com.securebank.dto.AuthDtos.*;
import com.securebank.entity.*;
import com.securebank.exception.ApiException;
import com.securebank.repository.*;
import com.securebank.security.JwtService;
import com.securebank.util.References;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class AuthService {
    public record Session(UserView user, String accessToken, String refreshToken) {}

    private final UserRepository users;
    private final UserService userService;
    private final RefreshTokenRepository tokens;
    private final LoginHistoryRepository logins;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final AuditService audit;
    private final AppProperties props;
    private final Clock clock;

    public AuthService(UserRepository users, UserService userService, RefreshTokenRepository tokens,
                       LoginHistoryRepository logins, PasswordEncoder encoder, JwtService jwt,
                       AuditService audit, AppProperties props, Clock clock) {
        this.users = users;
        this.userService = userService;
        this.tokens = tokens;
        this.logins = logins;
        this.encoder = encoder;
        this.jwt = jwt;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
    }

    @Transactional
    public Session register(Register request) {
        User user = userService.create(request.email(), request.phone(), request.fullName(),
                request.password(), RoleName.CUSTOMER);
        audit.record(user.getId(), "USER_REGISTERED", "USER", user.getId(), null);
        return issue(user);
    }

    /** noRollbackFor keeps the failed-login record even though the request is rejected. */
    @Transactional(noRollbackFor = ApiException.class)
    public Session login(Login request, String ip, String agent) {
        User user = users.findByEmailIgnoreCase(request.email().trim()).orElse(null);
        boolean ok = user != null && encoder.matches(request.password(), user.getPasswordHash()) && user.isActive();
        LoginHistory history = new LoginHistory();
        history.setUserId(user == null ? null : user.getId());
        history.setEmail(truncate(request.email(), 150));
        history.setSuccess(ok);
        history.setIpAddress(ip);
        history.setUserAgent(truncate(agent, 255));
        logins.save(history);
        if (!ok) throw unauthorized("Invalid email or password");
        audit.record(user.getId(), "LOGIN", "USER", user.getId(), null);
        return issue(user);
    }

    /** Rotates the refresh token. Reusing a revoked token signs the user out everywhere. */
    @Transactional(noRollbackFor = ApiException.class)
    public Session refresh(String raw) {
        if (raw == null || raw.isBlank()) throw unauthorized("Session expired");
        RefreshToken token = tokens.lockByHash(References.sha256(raw))
                .orElseThrow(() -> unauthorized("Session expired"));
        if (token.getRevokedAt() != null) {
            tokens.revokeAll(token.getUserId(), clock.instant());
            throw unauthorized("Session expired");
        }
        User user = userService.get(token.getUserId());
        if (token.getExpiresAt().isBefore(clock.instant()) || !user.isActive()) throw unauthorized("Session expired");
        token.setRevokedAt(clock.instant());
        return issue(user);
    }

    @Transactional
    public void logout(String raw) {
        if (raw == null) return;
        tokens.lockByHash(References.sha256(raw)).ifPresent(t -> t.setRevokedAt(clock.instant()));
    }

    @Transactional
    public Session changePassword(Long userId, PasswordChange request) {
        User user = userService.changePassword(userId, request);
        tokens.revokeAll(userId, clock.instant());
        return issue(user);
    }

    private Session issue(User user) {
        String raw = References.secretToken();
        RefreshToken token = new RefreshToken();
        token.setUserId(user.getId());
        token.setTokenHash(References.sha256(raw));
        token.setExpiresAt(clock.instant().plus(props.security().jwt().refreshTokenTtl()));
        tokens.save(token);
        return new Session(UserService.view(user), jwt.createAccessToken(user), raw);
    }

    private static ApiException unauthorized(String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", message);
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
