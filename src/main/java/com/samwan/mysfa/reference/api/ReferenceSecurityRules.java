package com.samwan.mysfa.reference.api;

import static org.springframework.http.HttpMethod.GET;

import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/**
 * Reference data is readable by every role, human or machine. Changing it needs the ADMIN role or
 * the {@link Permission#REFERENCE_DATA_MANAGE} permission from a user group.
 */
@Component
public class ReferenceSecurityRules implements RequestAuthorizationRules {

    static final String[] PATHS = {
            "/api/v1/account-ratings/**",
            "/api/v1/account-types/**",
            "/api/v1/activity-types/**",
            "/api/v1/contact-types/**",
            "/api/v1/countries/**",
            "/api/v1/departments/**",
            "/api/v1/industries/**",
            "/api/v1/lead-sources/**",
            "/api/v1/opportunity-types/**",
            "/api/v1/product-categories/**",
            "/api/v1/regions/**",
            "/api/v1/sales-stages/**",
            "/api/v1/visit-modes/**"};

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests
                .requestMatchers(GET, PATHS).hasAnyRole(Roles.ALL)
                .requestMatchers(PATHS).hasAnyAuthority("ROLE_" + Roles.ADMIN, Permission.REFERENCE_DATA_MANAGE.authority());
    }
}
