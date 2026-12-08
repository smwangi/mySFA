package com.samwan.mysfa.identity.api;

import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/**
 * Every member of staff can see their own profile and navigation. Managing users and groups
 * needs ADMIN or {@link Permission#USERS_MANAGE}; managing navigation needs ADMIN or
 * {@link Permission#NAVIGATION_MANAGE}.
 */
@Component
public class IdentitySecurityRules implements RequestAuthorizationRules {

    private static final String ADMIN = "ROLE_" + Roles.ADMIN;

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests
                .requestMatchers("/api/v1/me", "/api/v1/me/**").hasAnyRole(Roles.STAFF)
                .requestMatchers("/api/v1/users/**", "/api/v1/user-groups/**", "/api/v1/permissions/**")
                        .hasAnyAuthority(ADMIN, Permission.USERS_MANAGE.authority())
                .requestMatchers("/api/v1/navigation/**")
                        .hasAnyAuthority(ADMIN, Permission.NAVIGATION_MANAGE.authority());
    }
}
