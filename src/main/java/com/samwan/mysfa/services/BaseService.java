package com.samwan.mysfa.services;

import java.util.List;
import java.util.Optional;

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

    /** Inserts a new row. Any id on {@code entity} is ignored; the database assigns one. */
    T create(T entity);

    /**
     * Replaces the row with the given id by {@code entity}.
     *
     * @return the saved entity, or empty if no row has that id
     */
    Optional<T> replace(Long id, T entity);

    /**
     * Soft-deletes the row: it stays in the database with {@code deleted_at} set and disappears
     * from every read.
     *
     * @return false if no live row has that id (missing or already deleted)
     */
    boolean delete(Long id);
}
