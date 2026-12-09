package com.samwan.mysfa.audit.api;

import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/** The audit log is for admins and {@link Permission#AUDIT_READ} holders. */
@Component
public class AuditSecurityRules implements RequestAuthorizationRules {

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests.requestMatchers("/api/v1/audit-events", "/api/v1/audit-events/**")
                .hasAnyAuthority("ROLE_" + Roles.ADMIN, Permission.AUDIT_READ.authority());
    }
}
