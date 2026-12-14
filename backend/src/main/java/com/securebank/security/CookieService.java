package com.securebank.security;

import com.securebank.config.AppProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;

@Component
public class CookieService {
    public static final String ACCESS = "access_token";
    public static final String REFRESH = "refresh_token";
    private final AppProperties props;

    public CookieService(AppProperties props) {
        this.props = props;
    }

    public void write(HttpServletResponse res, String access, String refresh) {
        add(res, ACCESS, access, "/api", props.security().jwt().accessTokenTtl());
        add(res, REFRESH, refresh, "/api/auth", props.security().jwt().refreshTokenTtl());
    }

    public void clear(HttpServletResponse res) {
        add(res, ACCESS, "", "/api", Duration.ZERO);
        add(res, REFRESH, "", "/api/auth", Duration.ZERO);
    }

    private void add(HttpServletResponse res, String name, String value, String path, Duration age) {
        res.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, value)
                .httpOnly(true).secure(props.security().cookieSecure()).sameSite("Strict")
                .path(path).maxAge(age).build().toString());
    }
}
