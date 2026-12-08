package com.samwan.mysfa.identity.application;

import com.samwan.mysfa.identity.application.AccessCache.Access;
import com.samwan.mysfa.identity.application.UserService.SignIn;
import com.samwan.mysfa.identity.domain.User;
import com.samwan.mysfa.shared.security.AuthorityContributor;
import com.samwan.mysfa.shared.security.Permission;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Adds the permissions of the caller's user groups to every authenticated request, and refuses
 * callers whose profile is deactivated (ADR 0010). Signing in also links or creates the profile
 * on first use. Results are cached per token subject by {@link AccessCache}.
 */
@Component
class GroupPermissionsContributor implements AuthorityContributor {

    private final UserService users;
    private final UserGroupService groups;
    private final AccessCache cache;

    GroupPermissionsContributor(UserService users, UserGroupService groups, AccessCache cache) {
        this.users = users;
        this.groups = groups;
        this.cache = cache;
    }

    @Override
    public Collection<? extends GrantedAuthority> authoritiesFor(Jwt jwt) {
        if (jwt.getSubject() == null) {
            return List.of();
        }
        Access access = cache.get(jwt.getSubject(), subject -> load(jwt));
        if (!access.active()) {
            throw new DisabledException("The mySFA account is deactivated");
        }
        return access.authorities().stream().map(SimpleGrantedAuthority::new).toList();
    }

    private Access load(Jwt jwt) {
        Optional<User> user;
        try {
            user = users.signIn(SignIn.from(jwt));
        } catch (DataIntegrityViolationException e) {
            // Two first requests raced to create the same profile; the other one won.
            user = users.signIn(SignIn.from(jwt));
        }
        return user.map(u -> new Access(u.isActive(), groups.effectivePermissions(u.groupIds()).stream()
                        .map(Permission::authority).collect(Collectors.toUnmodifiableSet())))
                .orElse(Access.NONE);
    }
}
