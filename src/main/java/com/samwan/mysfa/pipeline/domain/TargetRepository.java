package com.samwan.mysfa.pipeline.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface TargetRepository extends Repository<Target, UUID>, JpaSpecificationExecutor<Target> {

    Optional<Target> findById(UUID id);

    Target save(Target target);

    void delete(Target target);
}
