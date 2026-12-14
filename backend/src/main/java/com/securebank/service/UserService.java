package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.dto.AuthDtos.*;
import com.securebank.entity.*;
import com.securebank.exception.ApiException;
import com.securebank.exception.InvalidTransactionException;
import com.securebank.exception.UserNotFoundException;
import com.securebank.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@Transactional
public class UserService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final CustomerLimitRepository limits;
    private final LoginHistoryRepository logins;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public UserService(UserRepository users, RoleRepository roles, CustomerLimitRepository limits,
                       LoginHistoryRepository logins, PasswordEncoder encoder, AuditService audit) {
        this.users = users;
        this.roles = roles;
        this.limits = limits;
        this.logins = logins;
        this.encoder = encoder;
        this.audit = audit;
    }

    public User create(String email, String phone, String fullName, String password, RoleName role) {
        String normalized = email.trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(normalized)) throw ApiException.conflict("Email is already registered");
        if (users.existsByPhone(phone)) throw ApiException.conflict("Phone number is already registered");
        User user = new User();
        user.setEmail(normalized);
        user.setPhone(phone);
        user.setFullName(fullName.trim());
        user.setPasswordHash(encoder.encode(password));
        user.getRoles().add(role(role));
        users.save(user);
        if (role == RoleName.CUSTOMER) ensureLimitRow(user.getId());
        return user;
    }

    public Role role(RoleName name) {
        return roles.findByName(name).orElseThrow(() -> ApiException.notFound("Role " + name));
    }

    /** Every customer needs this row: transfer processing locks it to serialise the daily limit. */
    public CustomerLimit ensureLimitRow(Long userId) {
        return limits.findById(userId).orElseGet(() -> {
            CustomerLimit limit = new CustomerLimit();
            limit.setUserId(userId);
            return limits.save(limit);
        });
    }

    public User get(Long id) {
        return users.findById(id).orElseThrow(() -> new UserNotFoundException("User not found"));
    }

    public static UserView view(User u) {
        return new UserView(u.getId(), u.getEmail(), u.getPhone(), u.getFullName(), u.getAddress(), u.isActive(),
                u.getRoles().stream().map(r -> r.getName().name()).sorted().toList(), u.getCreatedAt());
    }

    public UserView updateProfile(Long id, ProfileUpdate request) {
        User user = get(id);
        if (!user.getPhone().equals(request.phone()) && users.existsByPhone(request.phone())) {
            throw ApiException.conflict("Phone number is already registered");
        }
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone());
        user.setAddress(request.address());
        audit.record(id, "PROFILE_UPDATED", "USER", id, null);
        return view(user);
    }

    public User changePassword(Long id, PasswordChange request) {
        User user = get(id);
        if (!encoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidTransactionException("Current password is incorrect");
        }
        user.setPasswordHash(encoder.encode(request.newPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        audit.record(id, "PASSWORD_CHANGED", "USER", id, Map.of());
        return user;
    }

    @Transactional(readOnly = true)
    public List<LoginRecord> loginHistory(Long userId) {
        return logins.findTop30ByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(h -> new LoginRecord(h.isSuccess(), h.getIpAddress(), h.getUserAgent(), h.getCreatedAt()))
                .toList();
    }
}
