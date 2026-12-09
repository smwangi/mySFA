package com.samwan.mysfa.fieldwork.domain;

import java.util.Objects;

/** Guards for free-text fields; the API validates first, these catch programming errors. */
final class Texts {

    private Texts() {
    }

    static String required(String value, String field, int max) {
        Objects.requireNonNull(value, field);
        if (value.isBlank() || value.length() > max) {
            throw new IllegalArgumentException(field + " must be 1 to " + max + " characters");
        }
        return value.strip();
    }

    static String optional(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.length() > max) {
            throw new IllegalArgumentException(field + " must be at most " + max + " characters");
        }
        return value.strip();
    }
}
