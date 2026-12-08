package com.samwan.mysfa.identity.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/** Rules for the stable codes of groups, modules and menus (same format as reference data). */
public final class Codes {

    public static final int MAX = 40;
    public static final String PATTERN = "^[A-Z][A-Z0-9_]*$";
    private static final Pattern CODE = Pattern.compile(PATTERN);

    private Codes() {
    }

    static String require(String code) {
        Objects.requireNonNull(code, "code");
        if (code.length() > MAX || !CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("Invalid code: " + code);
        }
        return code;
    }

    static String requireText(String value, String field, int max) {
        Objects.requireNonNull(value, field);
        if (value.isBlank() || value.length() > max) {
            throw new IllegalArgumentException(field + " must be 1 to " + max + " characters");
        }
        return value.strip();
    }

    static String optionalText(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.length() > max) {
            throw new IllegalArgumentException(field + " must be at most " + max + " characters");
        }
        return value.strip();
    }
}
