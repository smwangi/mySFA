package com.samwan.mysfa.integrations.domain;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * A third-party system allowed to call the API. The identity provider authenticates it with
 * client credentials and gives it the INTEGRATION role; this registration decides whether mySFA
 * lets it in, says who runs it, and owns its webhooks.
 */
@Entity
@Table(name = "integration_clients")
public class IntegrationClient extends AggregateRoot {

    public static final int CLIENT_ID_MAX = 255;
    public static final int NAME_MAX = 200;
    public static final int DESCRIPTION_MAX = 2000;
    public static final int EMAIL_MAX = 320;

    /** The identity provider's client id, as tokens carry it in {@code client_id} or {@code azp}. */
    @Column(name = "client_id", nullable = false, updatable = false, length = CLIENT_ID_MAX)
    private String clientId;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    @Column(length = DESCRIPTION_MAX)
    private String description;

    @Column(name = "contact_email", length = EMAIL_MAX)
    private String contactEmail;

    @Column(nullable = false)
    private boolean active;

    /** Last authenticated request, to within the access cache's lifetime. Written directly, not versioned. */
    @Column(name = "last_seen_at", insertable = false, updatable = false)
    private Instant lastSeenAt;

    protected IntegrationClient() {
    }

    public IntegrationClient(UUID id, String clientId, String name, String description, String contactEmail) {
        super(id);
        this.clientId = Text.required(clientId, "client-id", CLIENT_ID_MAX);
        describe(name, description, contactEmail);
        this.active = true;
    }

    public void describe(String newName, String newDescription, String newContactEmail) {
        this.name = Text.required(newName, "name", NAME_MAX);
        this.description = Text.optional(newDescription, "description", DESCRIPTION_MAX);
        String email = Text.optional(newContactEmail, "contact-email", EMAIL_MAX);
        this.contactEmail = email == null ? null : email.toLowerCase(Locale.ROOT);
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    public String clientId() { return clientId; }
    public String name() { return name; }
    public String description() { return description; }
    public String contactEmail() { return contactEmail; }
    public boolean isActive() { return active; }
    public Instant lastSeenAt() { return lastSeenAt; }
}
