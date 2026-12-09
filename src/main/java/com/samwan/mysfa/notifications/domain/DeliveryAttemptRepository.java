package com.samwan.mysfa.notifications.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface DeliveryAttemptRepository extends Repository<DeliveryAttempt, UUID> {

    List<DeliveryAttempt> findByMessageIdOrderByAttemptedAt(UUID messageId);

    DeliveryAttempt save(DeliveryAttempt attempt);
}
