package com.samwan.mysfa.identity.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface UserGroupRepository extends Repository<UserGroup, UUID>, JpaSpecificationExecutor<UserGroup> {

    Optional<UserGroup> findById(UUID id);

    List<UserGroup> findAllByIdIn(Collection<UUID> ids);

    boolean existsByCode(String code);

    UserGroup save(UserGroup group);

    void delete(UserGroup group);
}
