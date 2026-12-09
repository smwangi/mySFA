package com.samwan.mysfa.notifications.domain;

public enum EmailStatus {
    /** Waiting to be sent, or to be retried. */
    PENDING,
    /** Accepted by the mail server. */
    SENT,
    /** Given up on: a permanent error, or too many attempts. Can be retried by hand. */
    FAILED
}
