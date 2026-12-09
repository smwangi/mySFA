package com.samwan.mysfa.audit.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One audit log entry. Entries are never changed or deleted.
 *
 * @param action         {@code CREATED}, {@code UPDATED}, {@code DELETED}, or a business event such as {@code OPPORTUNITY_WON}
 * @param subjectType    what kind of record was acted on, e.g. {@code Account}
 * @param subjectVersion the record's version after the change, when known
 * @param actor          the identity-provider subject of who did it, or {@code system}
 * @param clientIp       the caller's address, for changes made through the API
 * @param transactionId  the database transaction: entries of one request share it (0 until stored)
 * @param details        the business event's data as JSON, if any
 */
public record AuditEntry(UUID id, Instant occurredAt, String action, String subjectType, UUID subjectId,
        Long subjectVersion, String actor, String clientIp, long transactionId, String summary, String details) {

    public static final int ACTION_MAX = 40;
    public static final int SUBJECT_TYPE_MAX = 60;
    public static final int ACTOR_MAX = 255;
    public static final int CLIENT_IP_MAX = 45;
    public static final int SUMMARY_MAX = 255;

    public AuditEntry {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(subjectId, "subjectId");
        action = clip(Objects.requireNonNull(action, "action"), ACTION_MAX);
        subjectType = clip(Objects.requireNonNull(subjectType, "subjectType"), SUBJECT_TYPE_MAX);
        actor = clip(Objects.requireNonNull(actor, "actor"), ACTOR_MAX);
        clientIp = clientIp == null ? null : clip(clientIp, CLIENT_IP_MAX);
        summary = clip(Objects.requireNonNull(summary, "summary"), SUMMARY_MAX);
    }

    private static String clip(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
