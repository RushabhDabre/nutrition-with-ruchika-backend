package com.dietitian.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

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
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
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
            boolean originOk = origin != null && origin.startsWith(frontendUrl);
            boolean refererOk = referer != null && referer.startsWith(frontendUrl);

            if (!originOk && !refererOk) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"Request must originate from the website\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
