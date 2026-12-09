package com.samwan.mysfa.audit.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Where audit entries are kept. {@link #append} runs while JPA flushes a change, so implementations
 * must write with plain JDBC on the current transaction, never through JPA.
 */
public interface AuditLog {

    /** Stores the entry in the current transaction, stamping it with that transaction's id. */
    void append(AuditEntry entry);

    /** Entries matching the query, in id (time) order, up to {@code limit}. */
    List<AuditEntry> find(Query query, UUID after, int limit);

    /**
     * Filters; null means any. {@code from} is inclusive and {@code to} exclusive.
     *
     * @param newestFirst list newest entries first ({@code after} then means "older than")
     */
    record Query(String subjectType, UUID subjectId, String actor, String action, Instant from, Instant to,
            boolean newestFirst) {}
}
