package com.securebank.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.securebank.config.AppProperties;
import com.securebank.exception.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Fixed one-minute window per client address. In memory, so it applies to one instance only. */
public class RateLimitFilter extends OncePerRequestFilter {
    private record Window(long minute, AtomicInteger count) {}

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final AppProperties props;
    private final ObjectMapper mapper;

    public RateLimitFilter(AppProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        int limit = 0;
        if ("POST".equals(req.getMethod())) {
            if (path.equals("/api/auth/login") || path.equals("/api/auth/register")) {
                limit = props.security().authRequestsPerMinute();
            } else if (path.startsWith("/api/transfers")) {
                limit = props.security().transferRequestsPerMinute();
            }
        }
        if (limit > 0) {
            long minute = System.currentTimeMillis() / 60_000;
            windows.values().removeIf(w -> w.minute() < minute);
            Window window = windows.computeIfAbsent(req.getRemoteAddr() + path,
                    k -> new Window(minute, new AtomicInteger()));
            if (window.count().incrementAndGet() > limit) {
                res.setStatus(429);
                res.setContentType("application/json");
                mapper.writeValue(res.getOutputStream(),
                        ApiError.of(429, "RATE_LIMITED", "Too many requests. Wait a minute and retry.", path));
                return;
            }
        }
        chain.doFilter(req, res);
    }
}
