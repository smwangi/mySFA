package com.samwan.mysfa.shared.domain;

/**
 * Creating an object would duplicate one that already exists, e.g. a reference item with a code
 * that is already taken. The API returns 409 {@code conflict}.
 */
public class AlreadyExistsException extends RuntimeException {

    public AlreadyExistsException(String message) {
        super(message, null, false, false);
    }
}
