package com.dietitian.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * IMPORTANT: this is a stopgap, not the final auth story.
 * All /api/admin/** endpoints (bookings list, site settings edit,
 * testimonials CRUD, banners CRUD) require this single HTTP Basic admin
 * account, since there's no proper login system built yet for
 * Ruchika/staff. Swap for real JWT auth once the User/Dietitian login
 * module exists - see the dietitian-platform project notes.
 * Everything under /api/bookings/create-order, /api/bookings/verify-payment,
 * /api/bookings/availability*, /api/site-settings, /api/testimonials, and
 * /api/banners (GET only) stays public - these are read by anonymous
 * website visitors who don't have accounts.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.admin-username}")
    private String adminUsername;

    @Value("${app.admin-password}")
    private String adminPassword;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${app.cookie-secure:false}")
    private boolean cookieSecure;

    @Value("${app.cookie-same-site:Lax}")
    private String cookieSameSite;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public InMemoryUserDetailsManager userDetailsService(PasswordEncoder encoder) {
        UserDetails admin = User.withUsername(adminUsername)
                .password(encoder.encode(adminPassword))
                .roles("ADMIN")
                .build();
        return new InMemoryUserDetailsManager(admin);
    }

    /**
     * AuthenticationManager used by AuthService.
     */
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration
    ) throws Exception {

        return configuration.getAuthenticationManager();
    }

    /**
     * Stores authenticated SecurityContext in HTTP session.
     */
    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /**
     * CSRF token stored in XSRF-TOKEN cookie.
     * React reads this cookie and sends it back as X-XSRF-TOKEN.
     */
    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository =
                CookieCsrfTokenRepository.withHttpOnlyFalse();

        repository.setCookieCustomizer(cookie -> cookie
                .sameSite(cookieSameSite)
                .secure(cookieSecure)
        );

        return repository;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(List.of(
                "http://localhost:3000",
                "http://localhost:3001",
                "http://localhost:3002",
                frontendUrl
        ));

        configuration.setAllowedMethods(List.of(
                "GET",
                "POST",
                "PUT",
                "DELETE",
                "PATCH",
                "OPTIONS"
        ));

        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository())
                        .ignoringRequestMatchers(
                                "/api/bookings/create-order",
                                "/api/bookings/verify-payment",
                                "/api/webhooks/razorpay",
                                "/api/webhooks/whatsapp",
                                "/api/programs/create-order",
                                "/api/programs/verify-payment",
                                "/api/contact"
                        )
                )
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                /*
                 * Persist SecurityContext in HTTP session.
                 */
                .securityContext(sc ->
                        sc.securityContextRepository(
                                securityContextRepository()
                        )
                )
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/health").permitAll()
                    .requestMatchers("/api/uploads/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/admin/documents/*/view").permitAll()
                    .requestMatchers("/api/auth/login", "/api/auth/csrf").permitAll()
                    .requestMatchers("/api/auth/me", "/api/auth/logout").authenticated()
                    .requestMatchers("/api/webhooks/razorpay").permitAll()
                    .requestMatchers("/api/webhooks/whatsapp").permitAll()

                // Contact form - public submit
                .requestMatchers(HttpMethod.POST, "/api/contact").permitAll()

                // Programs - public read & checkout
                .requestMatchers(HttpMethod.GET, "/api/programs").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/programs/create-order").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/programs/verify-payment").permitAll()

                // Booking - public read/write (anonymous visitors book without an account)
                .requestMatchers(HttpMethod.GET, "/api/bookings/availability").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/bookings/availability-range").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/bookings/payment-status").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/bookings/create-order").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/bookings/verify-payment").permitAll()


                // Content - public read only, all writes go through /api/admin/**
                .requestMatchers(HttpMethod.GET, "/api/site-settings").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/testimonials").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/banners").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/help-areas").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/why-choose-me").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/services").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/faqs").permitAll()

                // Everything admin-only in one rule - bookings list, site
                // settings edit, testimonials CRUD, banners CRUD.
                .requestMatchers("/api/admin/**").authenticated()

                .anyRequest().authenticated()
            )
                .logout(logout -> logout

                        .logoutUrl("/api/auth/logout")

                        .invalidateHttpSession(true)

                        .clearAuthentication(true)

                        .deleteCookies("JSESSIONID")

                        .logoutSuccessHandler(
                                (request, response, authentication) ->
                                        response.setStatus(
                                                HttpServletResponse.SC_NO_CONTENT
                                        )
                        )
                );

        return http.build();
    }
}
