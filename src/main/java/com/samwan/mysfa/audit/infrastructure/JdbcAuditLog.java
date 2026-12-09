package com.samwan.mysfa.audit.infrastructure;

import com.samwan.mysfa.audit.domain.AuditEntry;
import com.samwan.mysfa.audit.domain.AuditLog;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Plain JDBC on the transaction's connection, so entries can be written while Hibernate flushes
 * and commit or roll back with the change they describe.
 */
@Repository
class JdbcAuditLog implements AuditLog {

    private final JdbcClient jdbc;

    JdbcAuditLog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void append(AuditEntry e) {
        jdbc.sql("""
                insert into audit_events (id, occurred_at, action, subject_type, subject_id, subject_version, actor,
                    client_ip, transaction_id, summary, details)
                values (:id, :occurredAt, :action, :subjectType, :subjectId, :subjectVersion, :actor,
                    :clientIp, pg_current_xact_id()::text::bigint, :summary, cast(:details as jsonb))
                """)
                .param("id", e.id())
                .param("occurredAt", Timestamp.from(e.occurredAt()))
                .param("action", e.action())
                .param("subjectType", e.subjectType())
                .param("subjectId", e.subjectId())
                .param("subjectVersion", e.subjectVersion())
                .param("actor", e.actor())
                .param("clientIp", e.clientIp())
                .param("summary", e.summary())
                .param("details", e.details())
                .update();
    }

    @Override
    public List<AuditEntry> find(Query q, UUID after, int limit) {
        List<String> where = new ArrayList<>();
        Map<String, Object> params = new LinkedHashMap<>();
        filter(where, params, "subject_type", "subjectType", q.subjectType());
        filter(where, params, "subject_id", "subjectId", q.subjectId());
        filter(where, params, "actor", "actor", q.actor());
        filter(where, params, "action", "action", q.action());
        if (q.from() != null) {
            where.add("occurred_at >= :from");
            params.put("from", Timestamp.from(q.from()));
        }
        if (q.to() != null) {
            where.add("occurred_at < :to");
            params.put("to", Timestamp.from(q.to()));
        }
        if (after != null) {
            where.add(q.newestFirst() ? "id < :after" : "id > :after");
            params.put("after", after);
        }
        String sql = "select * from audit_events"
                + (where.isEmpty() ? "" : " where " + String.join(" and ", where))
                + " order by id " + (q.newestFirst() ? "desc" : "asc") + " limit :limit";
        params.put("limit", limit);
        return jdbc.sql(sql).params(params).query(JdbcAuditLog::entry).list();
    }

    private static void filter(List<String> where, Map<String, Object> params, String column, String name, Object value) {
        if (value != null) {
            where.add(column + " = :" + name);
            params.put(name, value);
        }
    }

    private static AuditEntry entry(ResultSet rs, int row) throws SQLException {
        Long version = rs.getObject("subject_version", Long.class);
        return new AuditEntry(rs.getObject("id", UUID.class), rs.getTimestamp("occurred_at").toInstant(),
                rs.getString("action"), rs.getString("subject_type"), rs.getObject("subject_id", UUID.class),
                version, rs.getString("actor"), rs.getString("client_ip"),
                rs.getLong("transaction_id"), rs.getString("summary"), rs.getString("details"));
    }
}
