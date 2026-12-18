package com.samwan.mysfa.integrations.application;

import com.samwan.mysfa.integrations.domain.WebhookEventType;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The body of a delivery, the Standard Webhooks shape plus the event id:
 * {@code {"id": ..., "type": "account.created", "timestamp": ..., "data": {...}}}.
 *
 * <p>Payloads are thin on purpose: ids, versions and what the business event itself says, plus
 * {@code href}, the API path to fetch the current state with the client's own token. They carry
 * no more than the client could read through the API, and never go stale.
 */
@Component
class WebhookPayloads {

    private final JsonMapper json;

    WebhookPayloads(JsonMapper json) {
        this.json = json;
    }

    String build(UUID eventId, WebhookEventType type, Instant at, ObjectNode data) {
        ObjectNode body = json.createObjectNode();
        body.put("id", eventId.toString());
        body.put("type", type.wireName());
        body.put("timestamp", at.toString());
        body.set("data", data);
        return json.writeValueAsString(body);
    }

    /** The event's own fields, plus {@code href}. */
    ObjectNode data(Object event, String href) {
        ObjectNode data = json.valueToTree(event);
        if (href != null) {
            data.put("href", href);
        }
        return data;
    }

    ObjectNode change(UUID id, long version, String href) {
        ObjectNode data = json.createObjectNode();
        data.put("id", id.toString());
        data.put("version", version);
        if (href != null) {
            data.put("href", href);
        }
        return data;
    }

    ObjectNode empty() {
        return json.createObjectNode();
    }
}
