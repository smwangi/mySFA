package com.samwan.mysfa.audit.api;

import com.samwan.mysfa.audit.application.AuditService;
import com.samwan.mysfa.audit.application.AuditService.AuditFilter;
import com.samwan.mysfa.audit.application.AuditService.AuditRecord;
import com.samwan.mysfa.audit.domain.AuditEntry;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.PageQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The audit log (ADR 0015): read-only, newest first by default. */
@RestController
@RequestMapping("/api/v1/audit-events")
@Tag(name = "Audit log", description = "Who changed what, when and from where. Needs ADMIN or the audit-read permission.")
public class AuditController {

    public enum Order { NEWEST, OLDEST }

    /**
     * @param actor the identity-provider subject, or {@code system}
     * @param actorId the actor's user profile, if they are a mySFA user
     */
    public record AuditEventResponse(UUID id, Instant occurredAt, String action, String subjectType, UUID subjectId,
            Long subjectVersion, String actor, UUID actorId, String clientIp, long transactionId, String summary,
            JsonNode details) {}

    private final AuditService audit;
    private final JsonMapper json;

    AuditController(AuditService audit, JsonMapper json) {
        this.audit = audit;
        this.json = json;
    }

    @GetMapping
    @Operation(summary = "List audit events", description = "Filter by record, actor, action or time. Entries of one request share a transactionId.")
    public CursorPage<AuditEventResponse> list(
            @Parameter(description = "e.g. Account, Opportunity, Visit") @RequestParam(required = false) String subjectType,
            @RequestParam(required = false) UUID subjectId,
            @Parameter(description = "A user's profile id") @RequestParam(required = false) UUID actorId,
            @Parameter(description = "CREATED, UPDATED, DELETED, or a business event such as OPPORTUNITY_WON")
            @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "NEWEST") Order order,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        AuditFilter filter = new AuditFilter(subjectType, subjectId, actorId, action, from, to, order == Order.NEWEST);
        return CursorPage.of(audit.list(filter, page.after(), page.fetchSize()), page, r -> r.entry().id(), this::response);
    }

    private AuditEventResponse response(AuditRecord r) {
        AuditEntry e = r.entry();
        return new AuditEventResponse(e.id(), e.occurredAt(), e.action(), e.subjectType(), e.subjectId(), e.subjectVersion(),
                e.actor(), r.actorId(), e.clientIp(), e.transactionId(), e.summary(),
                e.details() == null ? null : json.readTree(e.details()));
    }
}
