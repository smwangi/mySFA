package com.samwan.mysfa.notifications.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface EmailMessageRepository extends Repository<EmailMessage, UUID>, JpaSpecificationExecutor<EmailMessage> {

    Optional<EmailMessage> findById(UUID id);

    boolean existsByDedupKey(String dedupKey);

    /**
     * Locks the message that has waited longest among those due, skipping any another instance
     * is already sending, so each message is sent by one dispatcher at a time.
     */
    @Query(value = """
            select * from email_messages
            where status = 'PENDING' and next_attempt_at <= :now
            order by next_attempt_at, id
            limit 1
            for update skip locked
            """, nativeQuery = true)
    Optional<EmailMessage> claimNextDue(Instant now);

    EmailMessage save(EmailMessage message);
}
