package com.samwan.mysfa.customers.api;

import static org.springframework.http.HttpMethod.DELETE;

import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/**
 * Every role works with accounts and contacts, within its data scope (ADR 0011). Deleting an
 * account, which also deletes its contacts, is limited to admins, managers, integrations and
 * holders of {@link Permission#CUSTOMERS_ACCESS_ALL}; reps deactivate accounts instead.
 */
@Component
public class CustomersSecurityRules implements RequestAuthorizationRules {

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests
                .requestMatchers(DELETE, "/api/v1/accounts/*").hasAnyAuthority(
                        "ROLE_" + Roles.ADMIN, "ROLE_" + Roles.SALES_MANAGER, "ROLE_" + Roles.INTEGRATION,
                        Permission.CUSTOMERS_ACCESS_ALL.authority())
                .requestMatchers("/api/v1/accounts/**", "/api/v1/contacts/**").hasAnyRole(Roles.ALL);
    }
}
