package com.samwan.mysfa.services;

import java.util.List;

/**
 * Basic CRUD operations shared by all mySFA services.
 *
 * @param <T> entity type
 */
public interface BaseService<T> {

    /**
     * @param isActive filter on the entity's {@code isactive} flag; {@code null} returns every row
     */
    List<T> fetchAll(Boolean isActive);

    /** @return the entity, or {@code null} if none exists with that id */
    T fetchOne(Long id);

    T save(T entity);

    T update(T entity);

    T saveorupdate(T entity);
}
