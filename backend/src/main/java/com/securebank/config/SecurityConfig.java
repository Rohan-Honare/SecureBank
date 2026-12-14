package com.securebank.config;

import com.securebank.exception.ApiError;
import com.securebank.security.JwtAuthFilter;
import com.securebank.security.JwtService;
import com.securebank.security.RateLimitFilter;
import com.securebank.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, JwtService jwt, UserRepository users,
                                    AppProperties props, ObjectMapper mapper) throws Exception {
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookiePath("/");

        http.cors(c -> c.configurationSource(corsSource(props)))
            .csrf(c -> c.csrfTokenRepository(csrfRepository)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .sessionAuthenticationStrategy((auth, req, res) -> { }))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/auth/logout").authenticated()
                .requestMatchers("/api/auth/**", "/error").permitAll()
                .requestMatchers("/api/admin/**", "/api/analytics/admin/**", "/api/analytics/transactions/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/fraud/**", "/api/analytics/fraud/**").hasAnyRole("FRAUD_ANALYST", "ADMIN")
                .requestMatchers("/api/fraud/**").hasRole("FRAUD_ANALYST")
                .requestMatchers("/api/accounts/**", "/api/beneficiaries/**", "/api/transfers/**",
                        "/api/transactions/**", "/api/analytics/customer/**").hasRole("CUSTOMER")
                .requestMatchers("/api/profile/**", "/api/notifications/**").authenticated()
                .anyRequest().denyAll())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> write(mapper, req, res, 401, "UNAUTHENTICATED", "Please sign in"))
                .accessDeniedHandler((req, res, ex) -> write(mapper, req, res, 403, "FORBIDDEN", "Access denied")))
            .addFilterBefore(new RateLimitFilter(props, mapper), UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(new JwtAuthFilter(jwt, users), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void write(ObjectMapper mapper, HttpServletRequest req, HttpServletResponse res,
                              int status, String code, String message) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        mapper.writeValue(res.getOutputStream(), ApiError.of(status, code, message, req.getRequestURI()));
    }

    private CorsConfigurationSource corsSource(AppProperties props) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(props.security().corsOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "Idempotency-Key"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
