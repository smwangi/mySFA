package com.samwan.mysfa.pipeline.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface OpportunityRepository extends Repository<Opportunity, UUID>, JpaSpecificationExecutor<Opportunity> {

    Optional<Opportunity> findById(UUID id);

    Opportunity save(Opportunity opportunity);

    void delete(Opportunity opportunity);
}
