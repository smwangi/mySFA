package com.samwan.mysfa.integrations.application;

import com.samwan.mysfa.integrations.application.ClientAccessCache.Registration;
import com.samwan.mysfa.integrations.domain.IntegrationClientRepository;
import com.samwan.mysfa.shared.security.AuthorityContributor;
import com.samwan.mysfa.shared.security.CurrentCaller;
import com.samwan.mysfa.shared.security.Roles;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Lets a machine client (a token with the INTEGRATION role) in only if an administrator has
 * registered it in mySFA and it is active (ADR 0017). The identity provider proves who the
 * client is; this decides whether mySFA deals with it. Refusals are 401.
 */
@Component
class RegisteredClientsOnly implements AuthorityContributor {

    private final IntegrationClientRepository clients;
    private final ClientAccessCache cache;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();

    RegisteredClientsOnly(IntegrationClientRepository clients, ClientAccessCache cache, TransactionTemplate tx, Clock clock,
            @Value("${spring.security.oauth2.resourceserver.jwt.authorities-claim-name:roles}") String rolesClaim) {
        this.clients = clients;
        this.cache = cache;
        this.tx = tx;
        this.clock = clock;
        roles.setAuthoritiesClaimName(rolesClaim);
        roles.setAuthorityPrefix("");
    }

    @Override
    public Collection<? extends GrantedAuthority> authoritiesFor(Jwt jwt) {
        if (roles.convert(jwt).stream().noneMatch(role -> Roles.INTEGRATION.equals(role.getAuthority()))) {
            return List.of();
        }
        String clientId = CurrentCaller.clientIdOf(jwt);
        if (clientId == null) {
            throw new DisabledException("The token does not say which client it was issued to");
        }
        Optional<Registration> registration = cache.get(clientId, this::load);
        if (registration.isEmpty()) {
            throw new DisabledException("The client is not registered in mySFA");
        }
        if (!registration.get().active()) {
            throw new DisabledException("The client is deactivated in mySFA");
        }
        return List.of();
    }

    /** Also records when the client was last seen (at most once per cache lifetime). */
    private Optional<Registration> load(String clientId) {
        return tx.execute(status -> clients.findByClientId(clientId).map(client -> {
            clients.touch(client.getId(), clock.instant());
            return new Registration(client.getId(), client.isActive());
        }));
    }
}
