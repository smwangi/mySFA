package com.samwan.mysfa.ai;

import static org.springframework.http.HttpMethod.POST;

import com.samwan.mysfa.shared.security.RequestAuthorizationRules;
import com.samwan.mysfa.shared.security.Roles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/** The AI assistant is for people only, never machine clients: it costs money per call. */
@Component
public class AiSecurityRules implements RequestAuthorizationRules {

    @Override
    public void apply(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry requests) {
        requests.requestMatchers(POST, "/ai/ask").hasAnyRole(Roles.STAFF);
    }
}
