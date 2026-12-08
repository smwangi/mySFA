package com.samwan.mysfa.shared.security;

import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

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

    public static boolean isAdmin() {
        return authorities().contains("ROLE_" + Roles.ADMIN);
    }

    public static boolean holds(Permission permission) {
        return isAdmin() || authorities().contains(permission.authority());
    }
}
