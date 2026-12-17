package com.samwan.mysfa.integrations.domain;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Where an integration client wants to hear about events, which events, and the secret that
 * signs each delivery. After a secret is rotated the previous one keeps signing too for a while,
 * so the receiver can switch over without rejecting anything.
 */
@Entity
@Table(name = "webhook_subscriptions")
public class WebhookSubscription extends AggregateRoot {

    public static final int URL_MAX = 2000;
    public static final int DESCRIPTION_MAX = 500;
    public static final int REASON_MAX = 500;

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID integrationClientId;

    @Column(nullable = false, length = URL_MAX)
    private String url;

    @Column(length = DESCRIPTION_MAX)
    private String description;

    @ElementCollection(fetch = FetchType.EAGER) // small, and part of the aggregate's state
    @CollectionTable(name = "webhook_subscription_events", joinColumns = @JoinColumn(name = "subscription_id"))
    @Convert(converter = WebhookEventTypeConverter.class)
    @Column(name = "event_type", nullable = false, length = 60)
    private Set<WebhookEventType> events = new HashSet<>();

    @Column(nullable = false, length = 100)
    private String secret;

    @Column(name = "previous_secret", length = 100)
    private String previousSecret;

    @Column(name = "previous_secret_expires_at")
    private Instant previousSecretExpiresAt;

    @Column(nullable = false)
    private boolean active;

    /** Why mySFA switched it off, e.g. the receiver answered 410 Gone; null when active or switched off by hand. */
    @Column(name = "disabled_reason", length = REASON_MAX)
    private String disabledReason;

    protected WebhookSubscription() {
    }

    /** @param url already checked against the URL policy */
    public WebhookSubscription(UUID id, UUID integrationClientId, String url, String description,
            Set<WebhookEventType> events, String secret) {
        super(id);
        this.integrationClientId = Objects.requireNonNull(integrationClientId, "integrationClientId");
        change(url, description, events);
        this.secret = Objects.requireNonNull(secret, "secret");
        this.active = true;
    }

    /** @param newUrl already checked against the URL policy */
    public void change(String newUrl, String newDescription, Set<WebhookEventType> newEvents) {
        this.url = Text.required(newUrl, "url", URL_MAX);
        this.description = Text.optional(newDescription, "description", DESCRIPTION_MAX);
        if (newEvents == null || newEvents.isEmpty()) {
            throw new BusinessRuleViolation("no-events", "Subscribe to at least one event type.");
        }
        if (newEvents.contains(WebhookEventType.PING)) {
            throw new BusinessRuleViolation("unknown-event-type", "webhook.ping is sent on request and cannot be subscribed to.");
        }
        events.clear();
        events.addAll(newEvents);
    }

    public void activate() {
        active = true;
        disabledReason = null;
    }

    /** @param reason why mySFA switched it off; null when the client or an admin did */
    public void deactivate(String reason) {
        active = false;
        disabledReason = Text.clip(reason, REASON_MAX);
    }

    /** A new secret signs from now on; the old one also signs until {@code now + overlap}. */
    public void rotateSecret(String newSecret, Instant now, Duration overlap) {
        if (previousSecretExpiresAt != null && now.isBefore(previousSecretExpiresAt)) {
            throw new BusinessRuleViolation("secret-rotation-in-progress",
                    "The previous secret still signs deliveries until " + previousSecretExpiresAt + ".");
        }
        if (overlap.isPositive()) {
            previousSecret = secret;
            previousSecretExpiresAt = now.plus(overlap);
        } else {
            previousSecret = null;
            previousSecretExpiresAt = null;
        }
        secret = Objects.requireNonNull(newSecret, "newSecret");
    }

    /** The secrets that sign a delivery made at {@code now}: the current one first. */
    public List<String> signingSecrets(Instant now) {
        List<String> secrets = new ArrayList<>(2);
        secrets.add(secret);
        if (previousSecret != null && now.isBefore(previousSecretExpiresAt)) {
            secrets.add(previousSecret);
        }
        return secrets;
    }

    public UUID integrationClientId() { return integrationClientId; }
    public String url() { return url; }
    public String description() { return description; }
    public Set<WebhookEventType> events() { return events.isEmpty() ? Set.of() : EnumSet.copyOf(events); }
    public boolean isActive() { return active; }
    public String disabledReason() { return disabledReason; }
    public Instant previousSecretExpiresAt() { return previousSecretExpiresAt; }
}
