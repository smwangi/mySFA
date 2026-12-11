package com.samwan.mysfa.integrations.domain;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;

/** Checks for free-text fields. */
final class Text {

    private Text() {
    }

    static String required(String value, String field, int max) {
        String text = optional(value, field, max);
        if (text == null) {
            throw new BusinessRuleViolation("invalid-" + field, "The " + field + " is required.");
        }
        return text;
    }

    /** Blank becomes null. */
    static String optional(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.strip();
        if (text.length() > max) {
            throw new BusinessRuleViolation("invalid-" + field, "The " + field + " is longer than " + max + " characters.");
        }
        return text;
    }

    static String clip(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
