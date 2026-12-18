package com.samwan.mysfa.integrations.application;

import com.samwan.mysfa.integrations.domain.DeliveryStatus;
import com.samwan.mysfa.integrations.domain.IntegrationClient;
import com.samwan.mysfa.integrations.domain.IntegrationClientRepository;
import com.samwan.mysfa.integrations.domain.WebhookDelivery;
import com.samwan.mysfa.integrations.domain.WebhookDeliveryAttempt;
import com.samwan.mysfa.integrations.domain.WebhookDeliveryAttemptRepository;
import com.samwan.mysfa.integrations.domain.WebhookDeliveryRepository;
import com.samwan.mysfa.integrations.domain.WebhookEventType;
import com.samwan.mysfa.integrations.domain.WebhookSubscription;
import com.samwan.mysfa.integrations.domain.WebhookSubscriptionRepository;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.security.CurrentCaller;
import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.Roles;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Webhook subscriptions and their deliveries. A machine client manages its own; administrators
 * and holders of {@link Permission#INTEGRATIONS_MANAGE} manage everyone's. Another client's
 * subscriptions are "not found".
 */
@Service
@Transactional
public class WebhookService {

    /** What a subscription is for. {@code url} is checked against the URL policy. */
    public record SubscriptionDetails(String url, String description, Set<WebhookEventType> events, boolean active) {}

    /** A subscription with a secret the caller has not seen yet: shown once, never again. */
    public record WithSecret(WebhookSubscription subscription, String secret) {}

    public record DeliveryFilter(DeliveryStatus status, String eventType) {}

    private final WebhookSubscriptionRepository subscriptions;
    private final WebhookDeliveryRepository deliveries;
    private final WebhookDeliveryAttemptRepository attempts;
    private final IntegrationClientRepository clients;
    private final WebhookUrlPolicy urls;
    private final WebhookPayloads payloads;
    private final IntegrationsProperties properties;
    private final Clock clock;

    WebhookService(WebhookSubscriptionRepository subscriptions, WebhookDeliveryRepository deliveries,
            WebhookDeliveryAttemptRepository attempts, IntegrationClientRepository clients, WebhookUrlPolicy urls,
            WebhookPayloads payloads, IntegrationsProperties properties, Clock clock) {
        this.subscriptions = subscriptions;
        this.deliveries = deliveries;
        this.attempts = attempts;
        this.clients = clients;
        this.urls = urls;
        this.payloads = payloads;
        this.properties = properties;
        this.clock = clock;
    }

    /** @param clientId only this client's (administrators); ignored for a machine client, which sees its own */
    @Transactional(readOnly = true)
    public List<WebhookSubscription> list(UUID clientId, UUID after, int fetchSize) {
        UUID owner = callerClient().orElse(clientId);
        return Pages.after(subscriptions, Pages.equal("integrationClientId", owner), after, fetchSize);
    }

    @Transactional(readOnly = true)
    public WebhookSubscription get(UUID id) {
        Optional<UUID> own = callerClient();
        return subscriptions.findById(id)
                .filter(s -> own.isEmpty() || own.get().equals(s.integrationClientId()))
                .orElseThrow(() -> new NotFoundException("Webhook", id));
    }

    /**
     * @param clientId the owner; a machine client may leave it out (it owns what it creates), an
     *                 administrator must give it
     */
    public WithSecret create(UUID clientId, SubscriptionDetails details) {
        Optional<UUID> own = callerClient();
        UUID owner;
        if (own.isPresent()) {
            if (clientId != null && !clientId.equals(own.get())) {
                throw new AccessDeniedException("A client can only create webhooks for itself.");
            }
            owner = own.get();
        } else {
            if (clientId == null) {
                throw new BusinessRuleViolation("client-required", "Say which integration client the webhook is for.");
            }
            owner = clients.findById(clientId).map(IntegrationClient::getId)
                    .orElseThrow(() -> new BusinessRuleViolation("unknown-client", "The integration client does not exist."));
        }
        String secret = WebhookSigner.newSecret();
        WebhookSubscription subscription = new WebhookSubscription(UuidV7.next(), owner, urls.check(details.url()),
                details.description(), details.events(), secret);
        if (!details.active()) {
            subscription.deactivate(null);
        }
        return new WithSecret(subscriptions.save(subscription), secret);
    }

    /** {@code edit} checks the caller's precondition and returns the subscription's new state. */
    public WebhookSubscription update(UUID id, Function<WebhookSubscription, SubscriptionDetails> edit) {
        WebhookSubscription subscription = get(id);
        SubscriptionDetails details = edit.apply(subscription);
        String url = Objects.equals(details.url(), subscription.url()) ? subscription.url() : urls.check(details.url());
        subscription.change(url, details.description(), details.events());
        if (details.active() && !subscription.isActive()) {
            subscription.activate();
        } else if (!details.active() && subscription.isActive()) {
            subscription.deactivate(null);
        }
        return subscription;
    }

    /** Deletes the subscription with its deliveries. */
    public void delete(UUID id, Consumer<WebhookSubscription> precondition) {
        WebhookSubscription subscription = get(id);
        precondition.accept(subscription);
        subscriptions.delete(subscription);
    }

    /** A new secret; the previous one keeps signing for the configured overlap. */
    public WithSecret rotateSecret(UUID id, Consumer<WebhookSubscription> precondition) {
        WebhookSubscription subscription = get(id);
        precondition.accept(subscription);
        String secret = WebhookSigner.newSecret();
        subscription.rotateSecret(secret, Instant.now(clock), properties.webhooks().secretRotationOverlap());
        return new WithSecret(subscriptions.save(subscription), secret);
    }

    /** Queues a {@code webhook.ping} delivery to check that the receiver works. */
    public WebhookDelivery ping(UUID id) {
        WebhookSubscription subscription = get(id);
        if (!subscription.isActive()) {
            throw new BusinessRuleViolation("webhook-inactive", "Activate the webhook first: inactive webhooks receive nothing.");
        }
        UUID eventId = UuidV7.next();
        Instant now = Instant.now(clock);
        String payload = payloads.build(eventId, WebhookEventType.PING, now, payloads.empty());
        return deliveries.save(new WebhookDelivery(UuidV7.next(), id, eventId, WebhookEventType.PING.wireName(), payload, now));
    }

    @Transactional(readOnly = true)
    public List<WebhookDelivery> deliveries(UUID subscriptionId, DeliveryFilter filter, UUID after, int fetchSize) {
        get(subscriptionId);
        Specification<WebhookDelivery> spec = Pages.allOf(Pages.equal("subscriptionId", subscriptionId),
                Pages.equal("status", filter.status()), Pages.equal("eventType", filter.eventType()));
        return Pages.after(deliveries, spec, after, fetchSize);
    }

    @Transactional(readOnly = true)
    public WebhookDelivery delivery(UUID subscriptionId, UUID deliveryId) {
        get(subscriptionId);
        return deliveries.findById(deliveryId)
                .filter(d -> d.subscriptionId().equals(subscriptionId))
                .orElseThrow(() -> new NotFoundException("Delivery", deliveryId));
    }

    @Transactional(readOnly = true)
    public List<WebhookDeliveryAttempt> attempts(UUID subscriptionId, UUID deliveryId) {
        delivery(subscriptionId, deliveryId);
        return attempts.findByDeliveryIdOrderByAttemptedAt(deliveryId);
    }

    /** Sends a delivered or failed delivery again, with a fresh set of retries. */
    public WebhookDelivery redeliver(UUID subscriptionId, UUID deliveryId) {
        WebhookDelivery delivery = delivery(subscriptionId, deliveryId);
        delivery.redeliver(Instant.now(clock));
        return deliveries.save(delivery);
    }

    /**
     * The caller's own registration if it is a machine client; empty for those who manage every
     * client's webhooks.
     */
    private Optional<UUID> callerClient() {
        if (CurrentCaller.holds(Permission.INTEGRATIONS_MANAGE)) {
            return Optional.empty();
        }
        if (!CurrentCaller.hasRole(Roles.INTEGRATION)) {
            throw new AccessDeniedException("Webhooks belong to integration clients.");
        }
        String clientId = CurrentCaller.clientId();
        return Optional.of((clientId == null ? Optional.<IntegrationClient>empty() : clients.findByClientId(clientId))
                .map(IntegrationClient::getId)
                .orElseThrow(() -> new AccessDeniedException("The client is not registered in mySFA.")));
    }
}
