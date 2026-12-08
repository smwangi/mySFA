package com.samwan.mysfa.pipeline.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface StageChangeRepository extends Repository<StageChange, UUID> {

    StageChange save(StageChange change);

    List<StageChange> findAllByOpportunityIdOrderByChangedAtAsc(UUID opportunityId);
}
