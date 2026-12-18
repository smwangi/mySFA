package com.samwan.mysfa.integrations.application;

import com.samwan.mysfa.integrations.domain.IntegrationClient;
import com.samwan.mysfa.integrations.domain.IntegrationClientRepository;
import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.Pages;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Onboarding machine clients: registering them, describing them, switching them off. */
@Service
@Transactional
public class IntegrationClientService {

    /** The editable details of a client; its identity provider client id is fixed. */
    public record ClientDetails(String name, String description, String contactEmail, boolean active) {}

    private final IntegrationClientRepository clients;
    private final ClientAccessCache cache;

    IntegrationClientService(IntegrationClientRepository clients, ClientAccessCache cache) {
        this.clients = clients;
        this.cache = cache;
    }

    @Transactional(readOnly = true)
    public List<IntegrationClient> list(Boolean active, String name, UUID after, int fetchSize) {
        Specification<IntegrationClient> spec = Pages.allOf(Pages.equal("active", active),
                Pages.containsIgnoringCase("name", name));
        return Pages.after(clients, spec, after, fetchSize);
    }

    @Transactional(readOnly = true)
    public IntegrationClient get(UUID id) {
        return clients.findById(id).orElseThrow(() -> new NotFoundException("Integration client", id));
    }

    public IntegrationClient register(String clientId, ClientDetails details) {
        String key = clientId == null ? null : clientId.strip();
        if (key != null && clients.existsByClientId(key)) {
            throw new AlreadyExistsException("Client " + key + " is already registered.");
        }
        IntegrationClient client = new IntegrationClient(UuidV7.next(), key, details.name(), details.description(),
                details.contactEmail());
        client.setActive(details.active());
        cache.evictAllAfterCommit();
        return clients.save(client);
    }

    /** {@code edit} checks the caller's precondition and returns the client's new details. */
    public IntegrationClient update(UUID id, Function<IntegrationClient, ClientDetails> edit) {
        IntegrationClient client = get(id);
        ClientDetails details = edit.apply(client);
        client.describe(details.name(), details.description(), details.contactEmail());
        client.setActive(details.active());
        cache.evictAllAfterCommit();
        return client;
    }

    /** Removes the registration with its webhooks and their deliveries; the client is refused from then on. */
    public void delete(UUID id, Consumer<IntegrationClient> precondition) {
        IntegrationClient client = get(id);
        precondition.accept(client);
        clients.delete(client);
        cache.evictAllAfterCommit();
    }
}
