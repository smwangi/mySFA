package com.samwan.mysfa.integrations.domain;

import com.samwan.mysfa.shared.domain.AggregateChanged.Change;
import java.util.Arrays;
import java.util.Optional;

/**
 * What a webhook can report. Each type has a stable name, e.g. {@code account.created}, which is
 * stored and sent to receivers: never rename one, only add or deprecate.
 *
 * <p>The created/updated/deleted types follow every change to the aggregate. The others are
 * business events with their own details (who the new owner is, how much was won).
 */
public enum WebhookEventType {

    ACCOUNT_CREATED("account.created", "Account", Change.CREATED, "An account was created"),
    ACCOUNT_UPDATED("account.updated", "Account", Change.UPDATED, "An account was changed"),
    ACCOUNT_DELETED("account.deleted", "Account", Change.DELETED, "An account was deleted"),
    ACCOUNT_REASSIGNED("account.reassigned", "Account", null, "An account was handed to another owner"),
    CONTACT_CREATED("contact.created", "Contact", Change.CREATED, "A contact was created"),
    CONTACT_UPDATED("contact.updated", "Contact", Change.UPDATED, "A contact was changed"),
    CONTACT_DELETED("contact.deleted", "Contact", Change.DELETED, "A contact was deleted"),
    PRODUCT_CREATED("product.created", "Product", Change.CREATED, "A product was created"),
    PRODUCT_UPDATED("product.updated", "Product", Change.UPDATED, "A product was changed"),
    PRODUCT_DELETED("product.deleted", "Product", Change.DELETED, "A product was deleted"),
    OPPORTUNITY_CREATED("opportunity.created", "Opportunity", Change.CREATED, "An opportunity was created"),
    OPPORTUNITY_UPDATED("opportunity.updated", "Opportunity", Change.UPDATED, "An opportunity was changed"),
    OPPORTUNITY_DELETED("opportunity.deleted", "Opportunity", Change.DELETED, "An opportunity was deleted"),
    OPPORTUNITY_WON("opportunity.won", "Opportunity", null, "An opportunity was won"),
    OPPORTUNITY_LOST("opportunity.lost", "Opportunity", null, "An opportunity was lost"),
    SALE_CREATED("sale.created", "Sale", Change.CREATED, "A sale was recorded"),
    SALE_UPDATED("sale.updated", "Sale", Change.UPDATED, "A sale was changed"),
    SALE_DELETED("sale.deleted", "Sale", Change.DELETED, "A sale was deleted"),
    TARGET_CREATED("target.created", "Target", Change.CREATED, "A sales target was set"),
    TARGET_UPDATED("target.updated", "Target", Change.UPDATED, "A sales target was changed"),
    TARGET_DELETED("target.deleted", "Target", Change.DELETED, "A sales target was deleted"),
    VISIT_CREATED("visit.created", "Visit", Change.CREATED, "A visit was scheduled or logged"),
    VISIT_UPDATED("visit.updated", "Visit", Change.UPDATED, "A visit was changed (including check-in, postponement, cancellation)"),
    VISIT_DELETED("visit.deleted", "Visit", Change.DELETED, "A visit was deleted"),
    VISIT_COMPLETED("visit.completed", "Visit", null, "A visit was completed"),
    /** Sent on request to check that a receiver works; cannot be subscribed to. */
    PING("webhook.ping", null, null, "A test delivery, sent when asked for");

    private final String wireName;
    private final String aggregateType;
    private final Change change;
    private final String description;

    WebhookEventType(String wireName, String aggregateType, Change change, String description) {
        this.wireName = wireName;
        this.aggregateType = aggregateType;
        this.change = change;
        this.description = description;
    }

    /** e.g. {@code account.created}. */
    public String wireName() {
        return wireName;
    }

    public String description() {
        return description;
    }

    public boolean isSubscribable() {
        return this != PING;
    }

    /** The type reporting a change to an aggregate, if receivers can hear about that kind of aggregate. */
    public static Optional<WebhookEventType> forChange(String aggregateType, Change change) {
        return Arrays.stream(values()).filter(t -> t.change == change && t.aggregateType.equals(aggregateType)).findFirst();
    }

    public static Optional<WebhookEventType> fromWireName(String name) {
        return Arrays.stream(values()).filter(t -> t.wireName.equals(name)).findFirst();
    }
}
