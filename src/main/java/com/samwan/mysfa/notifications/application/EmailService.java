package com.samwan.mysfa.notifications.application;

import com.samwan.mysfa.notifications.domain.DeliveryAttempt;
import com.samwan.mysfa.notifications.domain.DeliveryAttemptRepository;
import com.samwan.mysfa.notifications.domain.EmailKind;
import com.samwan.mysfa.notifications.domain.EmailMessage;
import com.samwan.mysfa.notifications.domain.EmailMessageRepository;
import com.samwan.mysfa.notifications.domain.EmailStatus;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.persistence.Pages;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Outgoing email for administrators: what was sent, what failed and why, and retrying. */
@Service
@Transactional(readOnly = true)
public class EmailService {

    private final EmailMessageRepository messages;
    private final DeliveryAttemptRepository attempts;
    private final Clock clock;

    EmailService(EmailMessageRepository messages, DeliveryAttemptRepository attempts, Clock clock) {
        this.messages = messages;
        this.attempts = attempts;
        this.clock = clock;
    }

    public record EmailFilter(EmailStatus status, EmailKind kind, UUID recipientUserId, String recipient) {}

    public List<EmailMessage> list(EmailFilter f, UUID after, int fetchSize) {
        Specification<EmailMessage> recipient = f.recipient() == null ? null
                : (root, q, cb) -> cb.equal(cb.lower(root.get("recipient")), f.recipient().strip().toLowerCase(Locale.ROOT));
        Specification<EmailMessage> spec = Pages.allOf(Pages.equal("status", f.status()), Pages.equal("kind", f.kind()),
                Pages.equal("recipientUserId", f.recipientUserId()), recipient);
        return Pages.after(messages, spec, after, fetchSize);
    }

    public EmailMessage get(UUID id) {
        return messages.findById(id).orElseThrow(() -> new NotFoundException("Email", id));
    }

    public List<DeliveryAttempt> attempts(UUID id) {
        get(id);
        return attempts.findByMessageIdOrderByAttemptedAt(id);
    }

    @Transactional
    public EmailMessage retry(UUID id) {
        EmailMessage message = get(id);
        message.retry(Instant.now(clock));
        return messages.save(message);
    }
}
