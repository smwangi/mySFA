package com.samwan.mysfa.notifications.application;

import com.samwan.mysfa.identity.StaffDirectory.StaffContact;
import com.samwan.mysfa.notifications.application.Outbox.Draft;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** The wording of each message. Plain text, so every mail client shows it the same way. */
@Component
class EmailComposer {

    private final DateTimeFormatter time;

    EmailComposer(NotificationProperties properties) {
        this.time = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm zzz", Locale.ENGLISH).withZone(properties.timeZone());
    }

    Draft accountAssigned(StaffContact to, String accountName) {
        return new Draft("Account assigned to you: " + accountName,
                greeting(to) + "The account \"" + accountName + "\" is now yours in mySFA." + footer());
    }

    Draft visitAssigned(StaffContact to, String accountName, String reason, Instant start, Instant end) {
        return new Draft("Visit to " + accountName + " on " + time.format(start),
                greeting(to) + "You are on a visit to " + accountName + ".\n\n" + visit(reason, start, end) + footer());
    }

    Draft visitReminder(StaffContact to, String accountName, String reason, Instant start, Instant end) {
        return new Draft("Reminder: visit to " + accountName + " on " + time.format(start),
                greeting(to) + "Your visit to " + accountName + " is coming up.\n\n" + visit(reason, start, end) + footer());
    }

    Draft visitOverdue(StaffContact to, String accountName, String reason, Instant start, Instant end) {
        return new Draft("Overdue: visit to " + accountName,
                greeting(to) + "Your visit to " + accountName + " was due to end at " + time.format(end)
                        + " but is not completed or cancelled. Please complete it with your report, postpone it, or"
                        + " cancel it.\n\n" + visit(reason, start, end) + footer());
    }

    private String visit(String reason, Instant start, Instant end) {
        return "Reason: " + reason + "\nStarts: " + time.format(start) + "\nEnds:   " + time.format(end) + "\n";
    }

    private static String greeting(StaffContact to) {
        return "Hello " + to.displayName() + ",\n\n";
    }

    private static String footer() {
        return "\n--\nSent by mySFA. Activity reminders can be turned off in your profile (activityAlerts).\n";
    }
}
