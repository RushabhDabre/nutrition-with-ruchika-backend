package com.dietitian.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;

/**
 * Checks Origin/Referer against the frontend URL for the two public
 * booking endpoints. This is a speed bump against casual scripts, NOT
 * real security - anyone using curl/Postman can set
 * `-H "Origin: https://yourdomain.com"` and walk straight through it.
 * The real protections are RateLimitFilter and the server-side Razorpay
 * signature verification in RazorpayService.
 */
@Component
public class OriginValidationFilter extends OncePerRequestFilter {

    @Value("${app.frontend-url}")
    private String frontendUrl;

    private static final String[] PROTECTED_PATHS = {
        "/api/bookings/create-order",
        "/api/bookings/verify-payment",
    };

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();
        boolean isProtected = false;
        for (String p : PROTECTED_PATHS) {
            if (path.equals(p)) {
                isProtected = true;
                break;
            }
        }

        if (isProtected) {
            String origin = request.getHeader("Origin");
            String referer = request.getHeader("Referer");
            boolean originOk = isAllowedFrontendLocation(origin);
            boolean refererOk = isAllowedFrontendLocation(referer);

            if (!originOk && !refererOk) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"Request must originate from the website\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
    
    private boolean isAllowedFrontendLocation(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }

        try {
            URI expected = URI.create(frontendUrl);
            URI actual = URI.create(value);

            if (!expected.getScheme().equalsIgnoreCase(actual.getScheme())
                    || !expected.getHost().equalsIgnoreCase(actual.getHost())) {
                return false;
            }

            return effectivePort(expected) == effectivePort(actual);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private int effectivePort(URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

}
