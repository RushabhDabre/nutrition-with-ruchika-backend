package com.dietitian.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simple in-memory per-IP rate limiter for the public booking
 * endpoints that can trigger payment/provider or booking work. Good enough for a single backend instance. If you ever scale
 * to multiple instances behind a load balancer, each instance counts
 * independently, so replace this with a shared store (Redis) at that
 * point.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_CREATE_ORDER_REQUESTS_PER_WINDOW = 5;
    private static final int MAX_PAYMENT_STATUS_REQUESTS_PER_WINDOW = 20;
    private static final long WINDOW_MILLIS = 60_000; // 1 minute

    private final ConcurrentHashMap<String, Window> requestCounts = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String requestUri = request.getRequestURI();
        boolean createOrderRequest = "POST".equals(request.getMethod()) && "/api/bookings/create-order".equals(requestUri);
        boolean paymentStatusRequest = "GET".equals(request.getMethod()) && "/api/bookings/payment-status".equals(requestUri);

        if (createOrderRequest || paymentStatusRequest) {
            String ip = extractClientIp(request);
            Window window = requestCounts.computeIfAbsent(ip + ":" + requestUri, k -> new Window());

            int maxRequests = createOrderRequest
                    ? MAX_CREATE_ORDER_REQUESTS_PER_WINDOW
                    : MAX_PAYMENT_STATUS_REQUESTS_PER_WINDOW;

            synchronized (window) {
                long now = System.currentTimeMillis();
                if (now - window.windowStart > WINDOW_MILLIS) {
                    window.windowStart = now;
                    window.count.set(0);
                }
                if (window.count.incrementAndGet() > maxRequests) {
                    response.setStatus(429);
                    response.setContentType("application/json");
                    response.getWriter().write(
                            createOrderRequest
                                    ? "{\"error\":\"Too many booking attempts. Please try again in a minute.\"}"
                                    : "{\"error\":\"Too many payment status checks. Please try again in a minute.\"}"
                    );
                    return;
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static class Window {
        volatile long windowStart = System.currentTimeMillis();
        final AtomicInteger count = new AtomicInteger(0);
    }
}
