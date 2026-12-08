package com.samwan.mysfa.shared.domain;

/**
 * The requested object does not exist, was deleted, or is outside the caller's data scope.
 * The API returns 404 {@code not-found}.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String what, Object id) {
        super(what + " " + id + " was not found.", null, false, false);
    }
}
