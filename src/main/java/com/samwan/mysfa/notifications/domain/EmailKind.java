package com.samwan.mysfa.notifications.domain;

/** Why a message was sent. */
public enum EmailKind {

    /** An account was given to the recipient. */
    ACCOUNT_ASSIGNED(false),
    /** The recipient was made lead of, or invited to, a visit. */
    VISIT_ASSIGNED(false),
    /** A visit the recipient is on starts soon. */
    VISIT_REMINDER(true),
    /** A visit the recipient is on has ended without being completed or cancelled. */
    VISIT_OVERDUE(true);

    private final boolean activityAlert;

    EmailKind(boolean activityAlert) {
        this.activityAlert = activityAlert;
    }

    /** Sent only to people who keep activity alerts on (their profile's {@code activityAlerts}). */
    public boolean isActivityAlert() {
        return activityAlert;
    }
}
