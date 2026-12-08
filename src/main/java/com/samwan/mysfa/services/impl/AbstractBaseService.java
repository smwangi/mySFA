package com.samwan.mysfa.services.impl;

import com.samwan.mysfa.model.EntityIds;
import com.samwan.mysfa.repository.BaseRepository;
import com.samwan.mysfa.services.BaseService;
import jakarta.persistence.criteria.Path;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generic {@link BaseService} implementation backed by a Spring Data repository.
 *
 * <p>The schema was ported from Oracle, so most entities store {@code isactive} as a
 * {@code NUMBER} (mapped to {@link BigInteger}: 1 = active, 0 = inactive) while a few use a real
 * boolean. {@link #fetchAll(Boolean)} translates the flag to whichever type the entity uses.
 */
@Transactional(readOnly = true)
public abstract class AbstractBaseService<T, R extends BaseRepository<T>> implements BaseService<T> {

    protected final R repository;

    protected AbstractBaseService(R repository) {
        this.repository = repository;
    }

    @Override
    public List<T> fetchAll(Boolean isActive) {
        if (isActive == null) {
            return repository.findAll();
        }
        return repository.findAll(isActive(isActive));
    }

    @Override
    public T fetchOne(Long id) {
        return repository.findById(id).orElse(null);
    }

    @Override
    @Transactional
    public T save(T entity) {
        return repository.save(entity);
    }

    @Override
    @Transactional
    public T update(T entity) {
        return repository.save(entity);
    }

    @Override
    @Transactional
    public T saveorupdate(T entity) {
        return repository.save(entity);
    }

    @Override
    @Transactional
    public T create(T entity) {
        EntityIds.set(entity, null);
        return repository.save(entity);
    }

    @Override
    @Transactional
    public Optional<T> replace(Long id, T entity) {
        if (!repository.existsById(id)) {
            return Optional.empty();
        }
        EntityIds.set(entity, id);
        return Optional.of(repository.save(entity));
    }

    @Override
    @Transactional
    public boolean delete(Long id) {
        if (!repository.existsById(id)) {
            return false;
        }
        repository.deleteById(id); // @SoftDelete turns this into an UPDATE ... SET deleted_at
        return true;
    }

    private Specification<T> isActive(boolean active) {
        return (root, query, cb) -> {
            Path<Object> flag = root.get("isactive");
            Class<?> type = flag.getJavaType();
            Object value = (type == Boolean.class || type == boolean.class)
                    ? active
                    : (active ? BigInteger.ONE : BigInteger.ZERO);
            return cb.equal(flag, value);
        };
    }
}
