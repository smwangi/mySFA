package com.samwan.mysfa.shared.api;

/**
 * An error the API reports with a specific {@link ProblemType}, e.g. a stale {@code If-Match}
 * (412) or an invalid pagination cursor (400). Handled by {@link ApiExceptionHandler}.
 */
public class ApiException extends RuntimeException {

    private final ProblemType type;

    public ApiException(ProblemType type, String detail) {
        super(detail, null, false, false);
        this.type = type;
    }

    public ProblemType type() {
        return type;
    }
}
