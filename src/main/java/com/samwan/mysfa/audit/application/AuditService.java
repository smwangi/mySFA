package com.samwan.mysfa.audit.application;

import com.samwan.mysfa.audit.domain.AuditEntry;
import com.samwan.mysfa.audit.domain.AuditLog;
import com.samwan.mysfa.identity.StaffDirectory;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads the audit log. Who may read it is decided by the request rules (AUDIT_READ). */
@Service
@Transactional(readOnly = true)
public class AuditService {

    private final AuditLog log;
    private final StaffDirectory staff;

    AuditService(AuditLog log, StaffDirectory staff) {
        this.log = log;
        this.staff = staff;
    }

    /**
     * @param actorId only entries by this user (their profile id); null for anyone
     */
    public record AuditFilter(String subjectType, UUID subjectId, UUID actorId, String action, Instant from, Instant to,
            boolean newestFirst) {}

    /** An entry, with the actor's profile id when they are a mySFA user. */
    public record AuditRecord(AuditEntry entry, UUID actorId) {}

    public List<AuditRecord> list(AuditFilter f, UUID after, int fetchSize) {
        String actor = null;
        if (f.actorId() != null) {
            Optional<String> subject = staff.subjectOf(f.actorId());
            if (subject.isEmpty()) {
                return List.of();
            }
            actor = subject.get();
        }
        List<AuditEntry> entries = log.find(new AuditLog.Query(f.subjectType(), f.subjectId(), actor, f.action(), f.from(),
                f.to(), f.newestFirst()), after, fetchSize);
        Map<String, UUID> ids = staff.userIdsOf(entries.stream().map(AuditEntry::actor).collect(Collectors.toSet()));
        return entries.stream().map(e -> new AuditRecord(e, ids.get(e.actor()))).toList();
    }
}
