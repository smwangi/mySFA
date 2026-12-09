package com.samwan.mysfa.notifications.application;

import com.samwan.mysfa.identity.StaffDirectory;
import com.samwan.mysfa.identity.StaffDirectory.StaffContact;
import com.samwan.mysfa.notifications.domain.EmailKind;
import com.samwan.mysfa.notifications.domain.EmailMessage;
import com.samwan.mysfa.notifications.domain.EmailMessageRepository;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Queues messages to staff in the caller's transaction; the dispatcher sends them later. */
@Component
class Outbox {

    private final EmailMessageRepository messages;
    private final StaffDirectory staff;
    private final Clock clock;

    Outbox(EmailMessageRepository messages, StaffDirectory staff, Clock clock) {
        this.messages = messages;
        this.staff = staff;
        this.clock = clock;
    }

    /** A message's subject and body, written for one recipient. */
    record Draft(String subject, String body) {}

    /**
     * Queues a message for the user, unless they are inactive, have turned activity alerts off
     * (for alert kinds), or the dedup key was used before.
     *
     * @return whether a message was queued
     */
    @Transactional(propagation = Propagation.MANDATORY)
    boolean queue(EmailKind kind, UUID userId, String dedupKey, Function<StaffContact, Draft> compose) {
        Optional<StaffContact> contact = staff.contactOf(userId);
        if (contact.isEmpty() || !contact.get().active() || (kind.isActivityAlert() && !contact.get().activityAlerts())) {
            return false;
        }
        if (dedupKey != null && messages.existsByDedupKey(dedupKey)) {
            return false;
        }
        Draft draft = compose.apply(contact.get());
        Instant now = Instant.now(clock);
        messages.save(new EmailMessage(UuidV7.next(), kind, userId, contact.get().email(), draft.subject(), draft.body(),
                dedupKey, now));
        return true;
    }
}
