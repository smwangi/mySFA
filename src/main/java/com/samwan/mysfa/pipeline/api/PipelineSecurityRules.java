package com.samwan.mysfa.pipeline.api;

import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;

import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/**
 * Every role works with opportunities and sales within its ownership scope; deleting them is for
 * admins, managers, integrations and {@link Permission#PIPELINE_ACCESS_ALL} holders. Everyone
 * reads targets; setting them needs ADMIN or {@link Permission#TARGETS_MANAGE}.
 */
@Component
public class PipelineSecurityRules implements RequestAuthorizationRules {

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests
                .requestMatchers(DELETE, "/api/v1/opportunities/*", "/api/v1/sales/*").hasAnyAuthority(
                        "ROLE_" + Roles.ADMIN, "ROLE_" + Roles.SALES_MANAGER, "ROLE_" + Roles.INTEGRATION,
                        Permission.PIPELINE_ACCESS_ALL.authority())
                .requestMatchers("/api/v1/opportunities/**", "/api/v1/sales/**").hasAnyRole(Roles.ALL)
                .requestMatchers(GET, "/api/v1/targets/**").hasAnyRole(Roles.ALL)
                .requestMatchers("/api/v1/targets/**").hasAnyAuthority("ROLE_" + Roles.ADMIN, Permission.TARGETS_MANAGE.authority());
    }
}
