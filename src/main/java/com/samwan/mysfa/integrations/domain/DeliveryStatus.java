package com.samwan.mysfa.integrations.domain;

public enum DeliveryStatus {
    /** Waiting for its next attempt. */
    PENDING,
    /** The receiver answered 2xx. */
    DELIVERED,
    /** Given up on; can be sent again by hand. */
    FAILED
}
