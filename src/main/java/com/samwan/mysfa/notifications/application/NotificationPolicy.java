package com.samwan.mysfa.notifications.application;

import com.samwan.mysfa.customers.AccountCreated;
import com.samwan.mysfa.customers.AccountReassigned;
import com.samwan.mysfa.customers.CustomerLookup;
import com.samwan.mysfa.fieldwork.VisitAssigned;
import com.samwan.mysfa.identity.StaffDirectory;
import com.samwan.mysfa.notifications.domain.EmailKind;
import com.samwan.mysfa.shared.security.CurrentCaller;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Turns business events into messages, in the transaction that publishes them, so a message is
 * queued exactly when its change commits. Nobody is told about work they gave themselves.
 */
@Component
class NotificationPolicy {

    private final Outbox outbox;
    private final EmailComposer composer;
    private final StaffDirectory staff;
    private final CustomerLookup customers;

    NotificationPolicy(Outbox outbox, EmailComposer composer, StaffDirectory staff, CustomerLookup customers) {
        this.outbox = outbox;
        this.composer = composer;
        this.staff = staff;
        this.customers = customers;
    }

    @EventListener
    void on(AccountCreated e) {
        if (e.ownerId() != null && !isCaller(e.ownerId())) {
            outbox.queue(EmailKind.ACCOUNT_ASSIGNED, e.ownerId(), null, to -> composer.accountAssigned(to, e.name()));
        }
    }

    @EventListener
    void on(AccountReassigned e) {
        if (e.newOwnerId() != null && !isCaller(e.newOwnerId())) {
            String name = accountName(e.accountId());
            outbox.queue(EmailKind.ACCOUNT_ASSIGNED, e.newOwnerId(), null, to -> composer.accountAssigned(to, name));
        }
    }

    @EventListener
    void on(VisitAssigned e) {
        String name = accountName(e.accountId());
        for (UUID userId : e.userIds()) {
            if (!isCaller(userId)) {
                outbox.queue(EmailKind.VISIT_ASSIGNED, userId, null,
                        to -> composer.visitAssigned(to, name, e.reason(), e.scheduledStart(), e.scheduledEnd()));
            }
        }
    }

    private String accountName(UUID accountId) {
        return customers.accountNames(Set.of(accountId)).getOrDefault(accountId, "an account");
    }

    private boolean isCaller(UUID userId) {
        Optional<UUID> caller = staff.userIdOf(CurrentCaller.subject());
        return caller.isPresent() && Objects.equals(caller.get(), userId);
    }
}
