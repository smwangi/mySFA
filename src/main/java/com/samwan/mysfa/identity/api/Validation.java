package com.samwan.mysfa.identity.api;

/** Formats shared by the identity request bodies. */
final class Validation {

    static final String CODE_MESSAGE = "must be upper-case letters, digits and underscores, starting with a letter";
    /** Digits with optional leading +, spaces, dashes and parentheses, e.g. {@code +254 712 345678}. */
    static final String PHONE = "^\\+?[0-9 ()-]{4,31}$";
    static final String HTTPS_URL = "^https://\\S+$";

    private Validation() {
    }
}
