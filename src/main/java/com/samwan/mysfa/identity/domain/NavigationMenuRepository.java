package com.samwan.mysfa.identity.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface NavigationMenuRepository extends Repository<NavigationMenu, UUID>, JpaSpecificationExecutor<NavigationMenu> {

    Optional<NavigationMenu> findById(UUID id);

    List<NavigationMenu> findAllByModuleIdInAndActiveTrueOrderByPositionAsc(Collection<UUID> moduleIds);

    boolean existsByModuleIdAndCode(UUID moduleId, String code);

    boolean existsByModuleId(UUID moduleId);

    NavigationMenu save(NavigationMenu menu);

    void delete(NavigationMenu menu);
}
