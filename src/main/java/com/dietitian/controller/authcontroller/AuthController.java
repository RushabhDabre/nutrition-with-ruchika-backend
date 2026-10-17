package com.dietitian.controller.authcontroller;

import com.dietitian.dto.LoginRequest;
import com.dietitian.models.employeemodels.Employee;
import com.dietitian.models.employeemodels.EmployeeRole;
import com.dietitian.service.authservice.AuthService;
import com.dietitian.service.employeeservice.EmployeeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final EmployeeService employeeService;

    public AuthController(AuthService authService, EmployeeService employeeService) {
        this.authService = authService;
        this.employeeService = employeeService;
    }

    /**
     * Login endpoint.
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

            return ResponseEntity.ok(buildAuthPayload(authentication.getName()));

        } catch (AuthenticationException ex) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error",
                            ex.getMessage() != null && !ex.getMessage().isBlank()
                                    ? ex.getMessage()
                                    : "Invalid username or password"
                    ));
        }
    }

    /**
     * Returns the currently authenticated employee / super admin.
     */
    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(buildAuthPayload(authentication.getName()));
    }

    private Map<String, Object> buildAuthPayload(String username) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("authenticated", true);
        payload.put("username", username);

        Optional<Employee> empOpt = employeeService.findByUsername(username);
        if (empOpt.isPresent()) {
            Employee emp = empOpt.get();
            payload.put("id", emp.getId());
            payload.put("displayName", emp.getDisplayName());
            payload.put("role", emp.getRole().name());
            if (emp.getRole() == EmployeeRole.SUPER_ADMIN) {
                payload.put("permissions", List.of("ALL"));
            } else {
                payload.put("permissions", employeeService.deserializePermissions(emp.getPermissions()));
            }
        } else {
            payload.put("role", "SUPER_ADMIN");
            payload.put("displayName", username);
            payload.put("permissions", List.of("ALL"));
        }

        return payload;
    }

    /**
     * Gives React the CSRF token.
     * React needs this before POST/PATCH/DELETE requests.
     */
    @GetMapping("/csrf")
    public ResponseEntity<?> csrf(CsrfToken csrfToken) {
        return ResponseEntity.ok(
                Map.of(
                        "token", csrfToken != null ? csrfToken.getToken() : ""
                )
        );
    }
}