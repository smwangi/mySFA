package com.samwan.mysfa.integrations.infrastructure;

import com.samwan.mysfa.integrations.domain.WebhookEventType;
import com.samwan.mysfa.integrations.domain.WebhookOutbox;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Plain JDBC, so it can run while Hibernate flushes, on the same connection and transaction. */
@Component
class JdbcWebhookOutbox implements WebhookOutbox {

    private final JdbcClient jdbc;

    JdbcWebhookOutbox(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<UUID> subscribersTo(WebhookEventType type) {
        return jdbc.sql("""
                        select s.id from webhook_subscriptions s
                        join webhook_subscription_events e on e.subscription_id = s.id and e.event_type = :type
                        join integration_clients c on c.id = s.client_id and c.active
                        where s.active
                        order by s.id
                        for key share of s
                        """)
                .param("type", type.wireName())
                .query(UUID.class)
                .list();
    }

    @Override
    public void enqueue(List<UUID> subscriptionIds, UUID eventId, WebhookEventType type, String payload, Instant now) {
        for (UUID subscriptionId : subscriptionIds) {
            jdbc.sql("""
                            insert into webhook_deliveries (id, subscription_id, event_id, event_type, payload, status,
                                attempts, cycle_attempts, next_attempt_at, created_at, version)
                            values (:id, :subscription, :event, :type, :payload, 'PENDING', 0, 0, :now, :now, 0)
                            """)
                    .param("id", UuidV7.next())
                    .param("subscription", subscriptionId)
                    .param("event", eventId)
                    .param("type", type.wireName())
                    .param("payload", payload)
                    .param("now", Timestamp.from(now))
                    .update();
        }
    }
}
