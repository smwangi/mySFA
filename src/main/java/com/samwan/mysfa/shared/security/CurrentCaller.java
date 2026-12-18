package com.samwan.mysfa.shared.security;

import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** The authenticated caller of the current request, for checks inside use cases. */
public final class CurrentCaller {

    private CurrentCaller() {
    }

    public static Set<String> authorities() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return Set.of();
        }
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toUnmodifiableSet());
    }

    /** The token subject, or null outside an authenticated request. */
    public static String subject() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? null : auth.getName();
    }

    /**
     * The OAuth2 client the caller's token was issued to, or null. For a machine client (client
     * credentials) this identifies the client itself.
     */
    public static String clientId() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token
                ? clientIdOf(token.getToken())
                : null;
    }

    /** {@code client_id} (RFC 9068), falling back to OpenID Connect's {@code azp}. */
    public static String clientIdOf(Jwt jwt) {
        String clientId = jwt.getClaimAsString("client_id");
        return clientId != null ? clientId : jwt.getClaimAsString("azp");
    }

    public static boolean hasRole(String role) {
        return authorities().contains("ROLE_" + role);
    }

    public static boolean isAdmin() {
        return authorities().contains("ROLE_" + Roles.ADMIN);
    }

    public static boolean holds(Permission permission) {
        return isAdmin() || authorities().contains(permission.authority());
    }
}
