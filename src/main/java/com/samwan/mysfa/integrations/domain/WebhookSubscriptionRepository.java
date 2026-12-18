package com.samwan.mysfa.integrations.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface WebhookSubscriptionRepository extends Repository<WebhookSubscription, UUID>,
        JpaSpecificationExecutor<WebhookSubscription> {

    Optional<WebhookSubscription> findById(UUID id);

    WebhookSubscription save(WebhookSubscription subscription);

    void delete(WebhookSubscription subscription);
}
