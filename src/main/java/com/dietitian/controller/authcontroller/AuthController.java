package com.dietitian.controller.authcontroller;

import com.dietitian.dto.LoginRequest;
import com.dietitian.service.authservice.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Login
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        try {
            Authentication authentication =
                    authService.login(
                            request.username(),
                            request.password(),
                            httpRequest,
                            httpResponse
                    );

            return ResponseEntity.ok(
                    Map.of(
                            "authenticated", true,
                            "username", authentication.getName()
                    )
            );

        } catch (AuthenticationException ex) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error",
                            "Invalid username or password"
                    ));
        }
    }

    /**
     * Returns the currently authenticated admin.
     * If the session is not authenticated,
     * Spring Security returns 401 before this method is called.
     */
    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication) {
        return ResponseEntity.ok(
                Map.of(
                        "authenticated", true,
                        "username", authentication.getName()
                )
        );
    }

    /**
     * Gives React the CSRF token.
     * React needs this before POST/PATCH/DELETE requests.
     */
    @GetMapping("/csrf")
    public ResponseEntity<?> csrf(CsrfToken csrfToken) {
        return ResponseEntity.ok(
                Map.of(
                        "token", csrfToken.getToken()
                )
        );
    }
}