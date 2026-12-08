package com.samwan.mysfa.reference.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

/**
 * Storage for one reference list. Deleted (soft-deleted) items are invisible to every method.
 * Only the operations the application needs are exposed, so there is no {@code findAll} that
 * could load a whole table.
 */
@NoRepositoryBean
public interface ReferenceItemRepository<T extends ReferenceItem> extends Repository<T, UUID>, JpaSpecificationExecutor<T> {

    Optional<T> findById(UUID id);

    T save(T item);

    void delete(T item);
}
