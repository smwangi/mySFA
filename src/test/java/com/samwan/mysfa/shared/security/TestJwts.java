package com.samwan.mysfa.shared.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Authenticated callers for MockMvc tests: a JWT with the given subject and roles. */
public final class TestJwts {

    private TestJwts() {
    }

    public static RequestPostProcessor as(String subject, String... roles) {
        return jwt()
                .jwt(token -> token.subject(subject))
                .authorities(Arrays.stream(roles).<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    /**
     * A person signing in with a verified email, authenticated through the application's real
     * authority converter, so group permissions and account status apply as in production.
     */
    public static RequestPostProcessor person(Converter<Jwt, Collection<GrantedAuthority>> authorities,
            String subject, String email, String... roles) {
        return jwt()
                .jwt(token -> token.subject(subject)
                        .claim("email", email)
                        .claim("email_verified", true)
                        .claim("given_name", "Test")
                        .claim("family_name", "Person")
                        .claim("roles", List.of(roles)))
                .authorities(authorities);
    }

    public static RequestPostProcessor admin() {
        return as("admin-1", Roles.ADMIN);
    }

    public static RequestPostProcessor manager() {
        return as("manager-1", Roles.SALES_MANAGER);
    }

    public static RequestPostProcessor rep() {
        return as("rep-1", Roles.SALES_REP);
    }

    public static RequestPostProcessor integration() {
        return as("integration-1", Roles.INTEGRATION);
    }
}
