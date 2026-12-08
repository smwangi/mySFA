package com.samwan.mysfa.shared.api.idempotency;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Persistence for {@link IdempotencyFilter}. Every statement auto-commits on its own, so a
 * claimed key is visible to concurrent requests immediately.
 */
@Component
class IdempotencyStore {

    record Claim(String caller, String key, String method, String path, String requestHash) {}

    record StoredRequest(String requestHash, boolean completed, int status, String contentType, String location,
                         String etag, byte[] body, Instant expiresAt) {}

    /** The parts of a completed response that a replay reproduces. */
    record StoredResponse(int status, String contentType, String location, String etag, byte[] body) {}

    private final JdbcClient jdbc;
    private final Clock clock;
    private final IdempotencyProperties properties;

    IdempotencyStore(JdbcClient jdbc, Clock clock, IdempotencyProperties properties) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.properties = properties;
    }

    /** @return true if this request now owns the key; false if it was already claimed. */
    boolean tryClaim(Claim claim) {
        Instant now = clock.instant();
        return jdbc.sql("""
                        insert into idempotency_keys
                            (caller, idempotency_key, request_method, request_path, request_hash, state, created_at, expires_at)
                        values (:caller, :key, :method, :path, :hash, 'IN_PROGRESS', :now, :expires)
                        on conflict (caller, idempotency_key) do nothing
                        """)
                .param("caller", claim.caller())
                .param("key", claim.key())
                .param("method", claim.method())
                .param("path", claim.path())
                .param("hash", claim.requestHash())
                .param("now", Timestamp.from(now))
                .param("expires", Timestamp.from(now.plus(properties.ttl())))
                .update() == 1;
    }

    Optional<StoredRequest> find(String caller, String key) {
        return jdbc.sql("""
                        select request_hash, state, response_status, response_type, response_location, response_etag,
                               response_body, expires_at
                        from idempotency_keys where caller = :caller and idempotency_key = :key
                        """)
                .param("caller", caller)
                .param("key", key)
                .query((rs, n) -> new StoredRequest(
                        rs.getString("request_hash"),
                        "COMPLETED".equals(rs.getString("state")),
                        rs.getInt("response_status"),
                        rs.getString("response_type"),
                        rs.getString("response_location"),
                        rs.getString("response_etag"),
                        rs.getBytes("response_body"),
                        rs.getTimestamp("expires_at").toInstant()))
                .optional();
    }

    void complete(String caller, String key, StoredResponse response) {
        jdbc.sql("""
                        update idempotency_keys
                        set state = 'COMPLETED', response_status = :status, response_type = :type,
                            response_location = :location, response_etag = :etag, response_body = :body
                        where caller = :caller and idempotency_key = :key
                        """)
                .param("status", response.status())
                .param("type", response.contentType())
                .param("location", response.location())
                .param("etag", response.etag())
                .param("body", response.body())
                .param("caller", caller)
                .param("key", key)
                .update();
    }

    /** Frees the key so the client can retry, e.g. after a server error. */
    void release(String caller, String key) {
        jdbc.sql("delete from idempotency_keys where caller = :caller and idempotency_key = :key")
                .param("caller", caller)
                .param("key", key)
                .update();
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
    void deleteExpired() {
        jdbc.sql("delete from idempotency_keys where expires_at < :now")
                .param("now", Timestamp.from(clock.instant()))
                .update();
    }
}
