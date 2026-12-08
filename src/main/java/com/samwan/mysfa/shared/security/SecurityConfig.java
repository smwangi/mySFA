package com.samwan.mysfa.shared.security;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.security.config.Customizer.withDefaults;

import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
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
 *   <li>Deny by default: every endpoint must be allowed explicitly, either below (public and
 *       operations endpoints) or by its module's {@link RequestAuthorizationRules} bean.</li>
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

    /**
     * Legacy resources not yet replaced by a bounded context: readable by every role, writable
     * only by ADMIN. Replaced by the pipeline context (Phase 8).
     */
    static final String[] LEGACY_RESOURCES = {"/opportunities/**"};

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JsonMapper json,
            ObjectProvider<RequestAuthorizationRules> moduleRules, ApiAuthoritiesConverter authorities) throws Exception {
        JwtAuthenticationConverter jwtConverter = new JwtAuthenticationConverter();
        jwtConverter.setJwtGrantedAuthoritiesConverter(authorities);
        var problems = new ProblemDetailsSecurityHandlers(json);
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth
                            // Public: landing page, error dispatch, liveness/readiness.
                            .requestMatchers("/", "/index.html", "/error").permitAll()
                            .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                            .requestMatchers("/actuator/**").hasRole(Roles.ADMIN)
                            // API docs are only served when API_DOCS_ENABLED=true (off by default).
                            .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
                            .requestMatchers(GET, LEGACY_RESOURCES).hasAnyRole(Roles.ALL)
                            .requestMatchers(LEGACY_RESOURCES).hasRole(Roles.ADMIN);
                    // Each bounded context's own endpoints.
                    moduleRules.orderedStream().forEach(rules -> rules.apply(auth));
                    auth.anyRequest().denyAll();
                })
                .oauth2ResourceServer(rs -> rs
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter))
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems));
        return http.build();
    }

    /** Roles from the token (claim and prefix as configured for Spring Boot) plus module contributions. */
    @Bean
    ApiAuthoritiesConverter apiAuthoritiesConverter(
            @Value("${spring.security.oauth2.resourceserver.jwt.authorities-claim-name:roles}") String rolesClaim,
            @Value("${spring.security.oauth2.resourceserver.jwt.authority-prefix:ROLE_}") String rolePrefix,
            ObjectProvider<AuthorityContributor> contributors) {
        return new ApiAuthoritiesConverter(rolesClaim, rolePrefix, contributors.orderedStream().toList());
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

}
