package com.samwan.mysfa.integrations.application;

import com.samwan.mysfa.customers.AccountReassigned;
import com.samwan.mysfa.fieldwork.VisitCompleted;
import com.samwan.mysfa.integrations.domain.WebhookEventType;
import com.samwan.mysfa.integrations.domain.WebhookOutbox;
import com.samwan.mysfa.pipeline.OpportunityLost;
import com.samwan.mysfa.pipeline.OpportunityWon;
import com.samwan.mysfa.shared.domain.AggregateChanged;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.node.ObjectNode;

/**
 * Turns business events into webhook deliveries, in the transaction that publishes them, so a
 * delivery is queued exactly when its change commits and never for a change that rolled back.
 * Aggregate changes arrive while Hibernate flushes: everything here uses plain JDBC.
 */
@Component
class WebhookEvents {

    /** Where clients read each kind of aggregate through the API. */
    private static final Map<String, String> PATHS = Map.of(
            "Account", "/api/v1/accounts/",
            "Contact", "/api/v1/contacts/",
            "Product", "/api/v1/products/",
            "Opportunity", "/api/v1/opportunities/",
            "Sale", "/api/v1/sales/",
            "Target", "/api/v1/targets/",
            "Visit", "/api/v1/visits/");

    private final WebhookOutbox outbox;
    private final WebhookPayloads payloads;
    private final Clock clock;

    WebhookEvents(WebhookOutbox outbox, WebhookPayloads payloads, Clock clock) {
        this.outbox = outbox;
        this.payloads = payloads;
        this.clock = clock;
    }

    @EventListener
    void on(AggregateChanged e) {
        long version = e.change() == AggregateChanged.Change.DELETED ? e.version() + 1 : e.version();
        WebhookEventType.forChange(e.type(), e.change())
                .ifPresent(type -> publish(type, payloads.change(e.id(), version, href(e.type(), e.id()))));
    }

    @EventListener
    void on(AccountReassigned e) {
        publish(WebhookEventType.ACCOUNT_REASSIGNED, payloads.data(e, href("Account", e.accountId())));
    }

    @EventListener
    void on(OpportunityWon e) {
        publish(WebhookEventType.OPPORTUNITY_WON, payloads.data(e, href("Opportunity", e.opportunityId())));
    }

    @EventListener
    void on(OpportunityLost e) {
        publish(WebhookEventType.OPPORTUNITY_LOST, payloads.data(e, href("Opportunity", e.opportunityId())));
    }

    @EventListener
    void on(VisitCompleted e) {
        publish(WebhookEventType.VISIT_COMPLETED, payloads.data(e, href("Visit", e.visitId())));
    }

    private void publish(WebhookEventType type, ObjectNode data) {
        List<UUID> subscribers = outbox.subscribersTo(type);
        if (subscribers.isEmpty()) {
            return;
        }
        UUID eventId = UuidV7.next();
        Instant now = Instant.now(clock);
        outbox.enqueue(subscribers, eventId, type, payloads.build(eventId, type, now, data), now);
    }

    private static String href(String aggregateType, UUID id) {
        String path = PATHS.get(aggregateType);
        return path == null ? null : path + id;
    }
}
