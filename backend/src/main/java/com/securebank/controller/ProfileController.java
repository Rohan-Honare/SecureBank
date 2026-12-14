package com.securebank.controller;

import com.securebank.dto.AuthDtos.*;
import com.securebank.security.CookieService;
import com.securebank.security.UserPrincipal;
import com.securebank.service.AuthService;
import com.securebank.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final UserService users;
    private final AuthService auth;
    private final CookieService cookies;

    public ProfileController(UserService users, AuthService auth, CookieService cookies) {
        this.users = users;
        this.auth = auth;
        this.cookies = cookies;
    }

    @GetMapping
    public UserView profile(@AuthenticationPrincipal UserPrincipal me) {
        return UserService.view(users.get(me.id()));
    }

    @PutMapping
    public UserView update(@AuthenticationPrincipal UserPrincipal me, @Valid @RequestBody ProfileUpdate request) {
        return users.updateProfile(me.id(), request);
    }

    @PutMapping("/password")
    public UserView password(@AuthenticationPrincipal UserPrincipal me, @Valid @RequestBody PasswordChange request,
                             HttpServletResponse res) {
        var session = auth.changePassword(me.id(), request);
        cookies.write(res, session.accessToken(), session.refreshToken());
        return session.user();
    }

    @GetMapping("/login-history")
    public List<LoginRecord> history(@AuthenticationPrincipal UserPrincipal me) {
        return users.loginHistory(me.id());
    }
}
