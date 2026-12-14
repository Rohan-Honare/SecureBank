package com.securebank.controller;

import com.securebank.dto.AuthDtos.*;
import com.securebank.security.CookieService;
import com.securebank.security.JwtAuthFilter;
import com.securebank.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final CookieService cookies;

    public AuthController(AuthService auth, CookieService cookies) {
        this.auth = auth;
        this.cookies = cookies;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserView register(@Valid @RequestBody Register request, HttpServletResponse res) {
        return signIn(auth.register(request), res);
    }

    @PostMapping("/login")
    public UserView login(@Valid @RequestBody Login request, HttpServletRequest req, HttpServletResponse res) {
        return signIn(auth.login(request, req.getRemoteAddr(), req.getHeader("User-Agent")), res);
    }

    @PostMapping("/refresh")
    public UserView refresh(HttpServletRequest req, HttpServletResponse res) {
        return signIn(auth.refresh(JwtAuthFilter.cookie(req, CookieService.REFRESH)), res);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest req, HttpServletResponse res) {
        auth.logout(JwtAuthFilter.cookie(req, CookieService.REFRESH));
        cookies.clear(res);
    }

    private UserView signIn(AuthService.Session session, HttpServletResponse res) {
        cookies.write(res, session.accessToken(), session.refreshToken());
        return session.user();
    }
}
