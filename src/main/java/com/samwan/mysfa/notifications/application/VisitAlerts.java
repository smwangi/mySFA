package com.samwan.mysfa.notifications.application;

import com.samwan.mysfa.customers.CustomerLookup;
import com.samwan.mysfa.fieldwork.VisitAgenda;
import com.samwan.mysfa.fieldwork.VisitAgenda.AgendaItem;
import com.samwan.mysfa.notifications.domain.EmailKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Activity alerts (the users' {@code activityAlerts} setting): a reminder before each visit and
 * a nudge when one runs past its end without being completed or cancelled. Each goes out once
 * per person and schedule: postponing a visit earns a fresh reminder.
 */
@Service
public class VisitAlerts {

    private final VisitAgenda agenda;
    private final CustomerLookup customers;
    private final Outbox outbox;
    private final EmailComposer composer;
    private final NotificationProperties properties;
    private final Clock clock;

    VisitAlerts(VisitAgenda agenda, CustomerLookup customers, Outbox outbox, EmailComposer composer,
            NotificationProperties properties, Clock clock) {
        this.agenda = agenda;
        this.customers = customers;
        this.outbox = outbox;
        this.composer = composer;
        this.properties = properties;
        this.clock = clock;
    }

    /** Queues the reminders and overdue alerts now due. @return how many messages were queued */
    @Transactional
    public int queueDue() {
        Instant now = Instant.now(clock);
        List<AgendaItem> upcoming = agenda.startingBetween(now, now.plus(properties.reminderAhead()));
        Instant overdueBefore = now.minus(properties.overdueAfter());
        List<AgendaItem> overdue = agenda.endedUnfinishedBetween(overdueBefore.minus(properties.overdueWindow()), overdueBefore);
        Map<UUID, String> names = customers.accountNames(
                java.util.stream.Stream.concat(upcoming.stream(), overdue.stream()).map(AgendaItem::accountId).collect(Collectors.toSet()));

        int queued = 0;
        for (AgendaItem v : upcoming) {
            String account = names.getOrDefault(v.accountId(), "an account");
            for (UUID userId : v.participants()) {
                String key = "visit-reminder:" + v.visitId() + ":" + userId + ":"
                        + v.scheduledStart() + ":" + v.scheduledEnd();
                if (outbox.queue(EmailKind.VISIT_REMINDER, userId, key,
                        to -> composer.visitReminder(to, account, v.reason(), v.scheduledStart(), v.scheduledEnd()))) {
                    queued++;
                }
            }
        }
        for (AgendaItem v : overdue) {
            String account = names.getOrDefault(v.accountId(), "an account");
            for (UUID userId : v.participants()) {
                String key = "visit-overdue:" + v.visitId() + ":" + userId + ":"
                        + v.scheduledStart() + ":" + v.scheduledEnd();
                if (outbox.queue(EmailKind.VISIT_OVERDUE, userId, key,
                        to -> composer.visitOverdue(to, account, v.reason(), v.scheduledStart(), v.scheduledEnd()))) {
                    queued++;
                }
            }
        }
        return queued;
    }
}
