package com.samwan.mysfa.customers.api;

/** Formats shared by the customers request bodies. */
final class Formats {

    /** Digits with optional leading +, spaces, dashes and parentheses, e.g. {@code +254 712 345678}. */
    static final String PHONE = "^\\+?[0-9 ()-]{4,31}$";
    static final String WEB_URL = "^https?://\\S+$";

    private Formats() {
    }
}
