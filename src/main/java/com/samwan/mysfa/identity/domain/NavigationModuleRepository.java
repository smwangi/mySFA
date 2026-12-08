package com.samwan.mysfa.identity.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface NavigationModuleRepository extends Repository<NavigationModule, UUID>, JpaSpecificationExecutor<NavigationModule> {

    Optional<NavigationModule> findById(UUID id);

    /** Navigation is small: the whole active tree is loaded to build a user's view. */
    List<NavigationModule> findAllByActiveTrueOrderByPositionAsc();

    boolean existsByCode(String code);

    NavigationModule save(NavigationModule module);

    void delete(NavigationModule module);
}
