package com.samwan.mysfa.shared.domain;

import java.util.UUID;

/**
 * Published for every insert, update and delete of an {@link AggregateRoot}, while the change is
 * flushed to the database (ADR 0015). Listeners run inside that flush: they must not use JPA,
 * only plain JDBC on the same transaction.
 *
 * @param type    the aggregate's class name, e.g. {@code Account}
 * @param version its version after the change
 */
public record AggregateChanged(String type, UUID id, long version, Change change) {

    public enum Change { CREATED, UPDATED, DELETED }
}
