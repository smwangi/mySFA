package com.samwan.mysfa.notifications.api;

import com.samwan.mysfa.notifications.application.EmailService;
import com.samwan.mysfa.notifications.application.EmailService.EmailFilter;
import com.samwan.mysfa.notifications.domain.DeliveryAttempt;
import com.samwan.mysfa.notifications.domain.EmailKind;
import com.samwan.mysfa.notifications.domain.EmailMessage;
import com.samwan.mysfa.notifications.domain.EmailStatus;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.PageQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The email outbox and delivery log (ADR 0015, legacy {@code email_logs}). */
@RestController
@RequestMapping("/api/v1/notifications/emails")
@Tag(name = "Email", description = "Outgoing email: what was sent, what failed and why. Needs ADMIN or the notifications-manage permission.")
public class EmailController {

    public record EmailSummary(UUID id, EmailKind kind, UUID recipientUserId, String recipient, String subject,
            EmailStatus status, int attempts, Instant nextAttemptAt, Instant sentAt, String lastError, Instant createdAt,
            String createdBy) {

        static EmailSummary of(EmailMessage m) {
            return new EmailSummary(m.getId(), m.kind(), m.recipientUserId(), m.recipient(), m.subject(), m.status(),
                    m.attempts(), m.nextAttemptAt(), m.sentAt(), m.lastError(), m.createdAt(), m.createdBy());
        }
    }

    public record AttemptResponse(Instant attemptedAt, boolean succeeded, String responseCode, String responseText) {

        static AttemptResponse of(DeliveryAttempt a) {
            return new AttemptResponse(a.attemptedAt(), a.succeeded(), a.responseCode(), a.responseText());
        }
    }

    /** A message in full, with every delivery attempt. */
    public record EmailResponse(EmailSummary summary, String body, List<AttemptResponse> deliveryAttempts) {}

    private final EmailService emails;

    EmailController(EmailService emails) {
        this.emails = emails;
    }

    @GetMapping
    @Operation(summary = "List outgoing email", description = "Oldest first. Filter by status to find failures.")
    public CursorPage<EmailSummary> list(
            @RequestParam(required = false) EmailStatus status,
            @RequestParam(required = false) EmailKind kind,
            @RequestParam(required = false) UUID recipientUserId,
            @RequestParam(required = false) String recipient,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        EmailFilter filter = new EmailFilter(status, kind, recipientUserId, recipient);
        return CursorPage.of(emails.list(filter, page.after(), page.fetchSize()), page, EmailMessage::getId, EmailSummary::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a message, its body and its delivery attempts")
    public EmailResponse get(@PathVariable UUID id) {
        return response(emails.get(id));
    }

    @PostMapping("/{id}/retry")
    @Operation(summary = "Retry a failed message", description = "Queues it to be sent again now. 422 (email-not-failed) unless it failed.")
    public EmailResponse retry(@PathVariable UUID id) {
        return response(emails.retry(id));
    }

    private EmailResponse response(EmailMessage m) {
        return new EmailResponse(EmailSummary.of(m), m.body(),
                emails.attempts(m.getId()).stream().map(AttemptResponse::of).toList());
    }
}
