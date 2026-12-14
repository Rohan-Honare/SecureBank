package com.securebank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties("app")
public record AppProperties(Security security, Queue queue) {

    public record Security(Jwt jwt,
                           @DefaultValue("true") boolean cookieSecure,
                           @DefaultValue("10") int authRequestsPerMinute,
                           @DefaultValue("30") int transferRequestsPerMinute,
                           @DefaultValue("http://localhost:5173") List<String> corsOrigins) {}

    public record Jwt(String secret, Duration accessTokenTtl, Duration refreshTokenTtl) {}

    public record Queue(@DefaultValue("true") boolean enabled, int workers, int capacity,
                        long pollIntervalMs, int leaseSeconds, int maxAttempts) {}
}
