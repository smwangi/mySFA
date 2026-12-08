package com.samwan.mysfa.shared.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/**
 * A caller's authorities: the token's roles ({@code ROLE_...}) plus whatever the modules'
 * {@link AuthorityContributor}s add (e.g. {@code PERM_...} from user groups).
 */
public class ApiAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    private final JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
    private final List<AuthorityContributor> contributors;

    public ApiAuthoritiesConverter(String rolesClaim, String rolePrefix, List<AuthorityContributor> contributors) {
        roles.setAuthoritiesClaimName(rolesClaim);
        roles.setAuthorityPrefix(rolePrefix);
        this.contributors = List.copyOf(contributors);
    }

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>(roles.convert(jwt));
        for (AuthorityContributor contributor : contributors) {
            authorities.addAll(contributor.authoritiesFor(jwt));
        }
        return authorities;
    }
}
