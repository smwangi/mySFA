package com.samwan.mysfa.shared.security;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.security.config.Customizer.withDefaults;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * HTTP security for the API (ADR 0003).
 *
 * <ul>
 *   <li>Stateless OAuth2 resource server: every request carries a JWT from the identity provider,
 *       validated for issuer, audience and signature. Roles come from the {@code roles} claim.</li>
 *   <li>Deny by default: every endpoint must be listed below with the roles it needs.</li>
 *   <li>CSRF protection is off because the API uses no cookies or sessions; credentials travel
 *       only in the {@code Authorization} header, which browsers never attach automatically.</li>
 * </ul>
 *
 * <p>These URL rules are the coarse baseline. Bounded contexts add finer, data-scoped checks in
 * their application layer ({@code @PreAuthorize}, row scoping).
 */
@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    /** Reference-data resources: readable by every role, writable only by ADMIN. */
    static final String[] REFERENCE_DATA = paths(
            "account-types", "activity-types", "countries", "industries", "lead-sources", "opportunities",
            "product-categories", "regions", "roles", "sales-stages", "system-menus", "system-modules",
            "visit-modes");

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JsonMapper json) throws Exception {
        var problems = new ProblemDetailsSecurityHandlers(json);
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Public: landing page, error dispatch, liveness/readiness.
                        .requestMatchers("/", "/index.html", "/error").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/actuator/**").hasRole(Roles.ADMIN)
                        // API docs are only served when API_DOCS_ENABLED=true (off by default).
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        // AI assistant: people only, never machine clients.
                        .requestMatchers(POST, "/ai/ask").hasAnyRole(Roles.STAFF)
                        // Reference data.
                        .requestMatchers(GET, REFERENCE_DATA).hasAnyRole(Roles.ALL)
                        .requestMatchers(REFERENCE_DATA).hasRole(Roles.ADMIN)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(rs -> rs
                        .jwt(withDefaults())
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems));
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.corsAllowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "If-Match", "Idempotency-Key"));
        cors.setExposedHeaders(List.of("Location", "ETag", "Retry-After", "Idempotent-Replayed"));
        cors.setAllowCredentials(false); // bearer tokens, no cookies
        cors.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }

    private static String[] paths(String... resources) {
        String[] patterns = new String[resources.length];
        for (int i = 0; i < resources.length; i++) {
            patterns[i] = "/" + resources[i] + "/**";
        }
        return patterns;
    }
}
