package com.samwan.mysfa.fieldwork.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface VisitRepository extends Repository<Visit, UUID>, JpaSpecificationExecutor<Visit> {

    Optional<Visit> findById(UUID id);

    List<Visit> findAllByIdIn(Collection<UUID> ids);

    boolean existsById(UUID id);

    @Query("""
            select v from Visit v where v.active and v.status in :statuses
            and v.scheduledStart >= :from and v.scheduledStart < :to order by v.scheduledStart, v.id""")
    List<Visit> findStartingBetween(Collection<VisitStatus> statuses, Instant from, Instant to);

    @Query("""
            select v from Visit v where v.active and v.status in :statuses
            and v.scheduledEnd >= :from and v.scheduledEnd < :to order by v.scheduledEnd, v.id""")
    List<Visit> findEndingBetween(Collection<VisitStatus> statuses, Instant from, Instant to);

    Visit save(Visit visit);

    void delete(Visit visit);
}
