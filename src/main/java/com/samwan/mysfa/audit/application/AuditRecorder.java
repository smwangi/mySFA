package com.samwan.mysfa.audit.application;

import com.samwan.mysfa.audit.domain.AuditEntry;
import com.samwan.mysfa.audit.domain.AuditLog;
import com.samwan.mysfa.customers.AccountReassigned;
import com.samwan.mysfa.fieldwork.VisitAssigned;
import com.samwan.mysfa.fieldwork.VisitCompleted;
import com.samwan.mysfa.pipeline.OpportunityLost;
import com.samwan.mysfa.pipeline.OpportunityWon;
import com.samwan.mysfa.shared.domain.AggregateChanged;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.JpaAuditingConfig;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the audit log (ADR 0015). Listeners run synchronously in the transaction making the
 * change, so an entry exists exactly when its change commits.
 *
 * <p>Every aggregate insert, update and delete is recorded. Business events add what a bare
 * update cannot say (a reassignment, a won deal). Events that only repeat a creation
 * ({@code AccountCreated}, {@code VisitScheduled}) are not recorded twice.
 */
@Component
class AuditRecorder {

    private final AuditLog log;
    private final AuditorAware<String> auditor;
    private final JsonMapper json;
    private final Clock clock;

    AuditRecorder(AuditLog log, AuditorAware<String> auditor, JsonMapper json, Clock clock) {
        this.log = log;
        this.auditor = auditor;
        this.json = json;
        this.clock = clock;
    }

    /** Runs inside Hibernate's flush: {@link AuditLog#append} uses JDBC only. */
    @EventListener
    void on(AggregateChanged e) {
        String change = e.change().name();
        append(change, e.type(), e.id(), e.version(), e.type() + " " + change.toLowerCase(Locale.ROOT), null);
    }

    @EventListener
    void on(AccountReassigned e) {
        append("ACCOUNT_REASSIGNED", "Account", e.accountId(), null, "Account handed to another owner", e);
    }

    @EventListener
    void on(OpportunityWon e) {
        append("OPPORTUNITY_WON", "Opportunity", e.opportunityId(), null, "Opportunity won", e);
    }

    @EventListener
    void on(OpportunityLost e) {
        append("OPPORTUNITY_LOST", "Opportunity", e.opportunityId(), null, "Opportunity lost", e);
    }

    @EventListener
    void on(VisitAssigned e) {
        append("VISIT_ASSIGNED", "Visit", e.visitId(), null, "People joined the visit", e);
    }

    @EventListener
    void on(VisitCompleted e) {
        append("VISIT_COMPLETED", "Visit", e.visitId(), null, "Visit completed", e);
    }

    private void append(String action, String subjectType, UUID subjectId, Long version, String summary, Object event) {
        String actor = auditor.getCurrentAuditor().orElse(JpaAuditingConfig.SYSTEM);
        log.append(new AuditEntry(UuidV7.next(), Instant.now(clock), action, subjectType, subjectId, version, actor,
                clientIp(), 0, summary, event == null ? null : json.writeValueAsString(event)));
    }

    /** The caller's address when the change comes through the API; null for jobs. */
    private static String clientIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request
                ? request.getRequest().getRemoteAddr()
                : null;
    }
}
