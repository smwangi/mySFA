package com.samwan.mysfa.shared.domain;

/**
 * A command was well-formed but breaks a business rule, e.g. moving a won opportunity back to
 * an earlier stage. The API returns 422 with the rule's {@code code}.
 */
public class BusinessRuleViolation extends RuntimeException {

    private final String code;

    public BusinessRuleViolation(String code, String message) {
        super(message);
        this.code = code;
    }

    /** Stable, machine-readable rule identifier, e.g. {@code opportunity-already-closed}. */
    public String code() {
        return code;
    }
}
