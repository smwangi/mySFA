package com.samwan.mysfa.integrations.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface WebhookDeliveryRepository extends Repository<WebhookDelivery, UUID>, JpaSpecificationExecutor<WebhookDelivery> {

    Optional<WebhookDelivery> findById(UUID id);

    WebhookDelivery save(WebhookDelivery delivery);

    /**
     * Locks the delivery that has waited longest among those due, skipping any another instance
     * is already sending. Deliveries wait while their subscription or client is switched off.
     */
    @Query(value = """
            select d.* from webhook_deliveries d
            join webhook_subscriptions s on s.id = d.subscription_id and s.active
            join integration_clients c on c.id = s.client_id and c.active
            where d.status = 'PENDING' and d.next_attempt_at <= :now
            order by d.next_attempt_at, d.id
            limit 1
            for update of d skip locked
            """, nativeQuery = true)
    Optional<WebhookDelivery> claimNextDue(Instant now);

    /** Forgets finished deliveries (and their attempts) created before {@code before}. */
    @Modifying
    @Query(value = "delete from webhook_deliveries where status <> 'PENDING' and created_at < :before", nativeQuery = true)
    int deleteFinishedBefore(Instant before);
}
