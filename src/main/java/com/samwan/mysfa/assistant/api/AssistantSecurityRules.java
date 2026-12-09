package com.samwan.mysfa.assistant.api;

import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/** The assistant is for people only, never machine clients: it costs money per call and acts as its user. */
@Component
public class AssistantSecurityRules implements RequestAuthorizationRules {

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests.requestMatchers("/api/v1/assistant/**").hasAnyRole(Roles.STAFF);
    }
}
