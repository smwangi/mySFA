package com.samwan.mysfa.fieldwork.infrastructure;

import com.samwan.mysfa.fieldwork.domain.VisitChangeLog;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Reads the change feed straight from the tables, because JPA hides soft-deleted rows and the
 * feed must report them as deletions. Uses the {@code visits_changes} index.
 */
@Repository
class JdbcVisitChangeLog implements VisitChangeLog {

    private static final UUID NONE = new UUID(0, 0);

    private static final String SQL = """
            select v.id, coalesce(v.deleted_at, v.updated_at) as changed_at, v.deleted_at is not null as deleted
            from visits v
            where (coalesce(v.deleted_at, v.updated_at), v.id) > (:afterAt, :afterId)
              and (:everything
                   or v.lead_id in (:leads)
                   or exists (select 1 from visit_attendees a
                              where a.visit_id = v.id and a.user_id = :attendee
                                and (a.deleted_at is null or v.deleted_at is not null)))
            order by changed_at, v.id
            limit :limit
            """;

    private final JdbcClient jdbc;

    JdbcVisitChangeLog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<VisitChange> after(Instant afterAt, UUID afterId, Set<UUID> leads, UUID attendee, int limit) {
        return jdbc.sql(SQL)
                .param("afterAt", OffsetDateTime.ofInstant(afterAt, ZoneOffset.UTC))
                .param("afterId", afterId == null ? NONE : afterId)
                .param("everything", leads == null)
                .param("leads", leads == null || leads.isEmpty() ? List.of(NONE) : List.copyOf(leads))
                .param("attendee", attendee == null ? NONE : attendee)
                .param("limit", limit)
                .query((rs, n) -> new VisitChange(rs.getObject("id", UUID.class),
                        rs.getObject("changed_at", OffsetDateTime.class).toInstant(), rs.getBoolean("deleted")))
                .list();
    }
}
