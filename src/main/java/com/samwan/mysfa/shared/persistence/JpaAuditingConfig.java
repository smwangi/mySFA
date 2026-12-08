package com.samwan.mysfa.shared.persistence;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Fills the audit columns of {@link com.samwan.mysfa.shared.domain.AggregateRoot}: who (the
 * token's subject, or {@value #SYSTEM} outside a request) and when (UTC {@link Instant}).
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(auditorAwareRef = "auditor", dateTimeProviderRef = "auditingTime")
public class JpaAuditingConfig {

    /** Recorded as the author of changes made outside an authenticated request (jobs, startup). */
    public static final String SYSTEM = "system";

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    AuditorAware<String> auditor() {
        return () -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
                return Optional.of(SYSTEM);
            }
            return Optional.of(auth.getName());
        };
    }

    @Bean
    DateTimeProvider auditingTime(Clock clock) {
        return () -> Optional.of(Instant.now(clock));
    }
}
