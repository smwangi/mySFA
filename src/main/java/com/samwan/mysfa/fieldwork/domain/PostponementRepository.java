package com.samwan.mysfa.fieldwork.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface PostponementRepository extends Repository<Postponement, UUID> {

    Postponement save(Postponement postponement);

    List<Postponement> findAllByVisitIdOrderByPostponedAtAsc(UUID visitId);
}
