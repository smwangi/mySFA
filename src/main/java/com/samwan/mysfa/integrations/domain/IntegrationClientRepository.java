package com.samwan.mysfa.integrations.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface IntegrationClientRepository extends Repository<IntegrationClient, UUID>,
        JpaSpecificationExecutor<IntegrationClient> {

    Optional<IntegrationClient> findById(UUID id);

    Optional<IntegrationClient> findByClientId(String clientId);

    boolean existsByClientId(String clientId);

    IntegrationClient save(IntegrationClient client);

    void delete(IntegrationClient client);

    /** Records a sign-in without a version bump or an audit entry: it is bookkeeping. */
    @Modifying
    @Query("update IntegrationClient c set c.lastSeenAt = :at where c.id = :id")
    void touch(UUID id, Instant at);
}
