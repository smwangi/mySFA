package com.samwan.mysfa.shared.security;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;

/**
 * URL authorization rules contributed by a bounded context (ADR 0003). Each module declares a
 * bean listing its own endpoints and the roles they need; {@link SecurityConfig} applies every
 * such bean and denies everything else. This keeps a module's access rules next to its
 * controllers instead of in a central list.
 */
@FunctionalInterface
public interface RequestAuthorizationRules {

    void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests);
}
