package com.samwan.mysfa.catalog.api;

import static org.springframework.http.HttpMethod.GET;

import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/** Everyone may read the catalog; changing it needs ADMIN or {@link Permission#CATALOG_MANAGE}. */
@Component
public class CatalogSecurityRules implements RequestAuthorizationRules {

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests
                .requestMatchers(GET, "/api/v1/products/**").hasAnyRole(Roles.ALL)
                .requestMatchers("/api/v1/products/**").hasAnyAuthority("ROLE_" + Roles.ADMIN, Permission.CATALOG_MANAGE.authority());
    }
}
