package com.samwan.mysfa.integrations.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface WebhookDeliveryAttemptRepository extends Repository<WebhookDeliveryAttempt, UUID> {

    WebhookDeliveryAttempt save(WebhookDeliveryAttempt attempt);

    List<WebhookDeliveryAttempt> findByDeliveryIdOrderByAttemptedAt(UUID deliveryId);
}
