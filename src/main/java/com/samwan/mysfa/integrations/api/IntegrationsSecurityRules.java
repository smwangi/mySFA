package com.samwan.mysfa.integrations.api;

import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/**
 * Onboarding clients is for admins and {@link Permission#INTEGRATIONS_MANAGE} holders. Webhooks
 * are also open to machine clients, which see only their own.
 */
@Component
public class IntegrationsSecurityRules implements RequestAuthorizationRules {

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests
                .requestMatchers("/api/v1/integration-clients/**")
                .hasAnyAuthority("ROLE_" + Roles.ADMIN, Permission.INTEGRATIONS_MANAGE.authority())
                .requestMatchers("/api/v1/webhooks/**")
                .hasAnyAuthority("ROLE_" + Roles.ADMIN, Permission.INTEGRATIONS_MANAGE.authority(), "ROLE_" + Roles.INTEGRATION);
    }
}
