package com.samwan.mysfa.fieldwork.api;

import static org.springframework.http.HttpMethod.DELETE;

import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/**
 * Every role works with visits within its scope; deleting them is for admins, managers,
 * integrations and {@link Permission#FIELDWORK_ACCESS_ALL} holders.
 */
@Component
public class FieldworkSecurityRules implements RequestAuthorizationRules {

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests
                .requestMatchers(DELETE, "/api/v1/visits/*").hasAnyAuthority(
                        "ROLE_" + Roles.ADMIN, "ROLE_" + Roles.SALES_MANAGER, "ROLE_" + Roles.INTEGRATION,
                        Permission.FIELDWORK_ACCESS_ALL.authority())
                .requestMatchers("/api/v1/visits/**").hasAnyRole(Roles.ALL);
    }
}
