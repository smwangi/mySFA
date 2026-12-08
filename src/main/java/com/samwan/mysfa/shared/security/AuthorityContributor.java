package com.samwan.mysfa.shared.security;

import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Adds authorities to an authenticated caller beyond the token's roles, e.g. the permissions of
 * the caller's mySFA user groups (ADR 0010). Runs once per request (implementations cache).
 */
@FunctionalInterface
public interface AuthorityContributor {

    /**
     * @throws org.springframework.security.authentication.DisabledException to reject a caller
     *         whose account is disabled in mySFA
     */
    Collection<? extends GrantedAuthority> authoritiesFor(Jwt jwt);
}
