package com.samwan.mysfa.fieldwork.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface VisitRepository extends Repository<Visit, UUID>, JpaSpecificationExecutor<Visit> {

    Optional<Visit> findById(UUID id);

    List<Visit> findAllByIdIn(Collection<UUID> ids);

    boolean existsById(UUID id);

    Visit save(Visit visit);

    void delete(Visit visit);
}
