package com.samwan.mysfa.shared.api;

/**
 * Optimistic concurrency over HTTP (ADR 0005): responses carry the aggregate version as a strong
 * ETag; updates must send it back in {@code If-Match}.
 */
public final class ETags {

    private ETags() {
    }

    /** The strong ETag for a version, e.g. {@code "3"}. */
    public static String of(long version) {
        return "\"" + version + "\"";
    }

    /**
     * Checks an {@code If-Match} header against the current version.
     *
     * @throws ApiException 428 if the header is missing, 412 if no listed tag matches
     */
    public static void requireMatch(String ifMatch, long currentVersion) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new ApiException(ProblemType.PRECONDITION_REQUIRED,
                    "Send the resource's current ETag in an If-Match header.");
        }
        if (ifMatch.trim().equals("*")) {
            return;
        }
        String current = of(currentVersion);
        for (String tag : ifMatch.split(",")) {
            // If-Match uses strong comparison: weak tags (W/"...") never match (RFC 9110 §13.1.1).
            if (tag.trim().equals(current)) {
                return;
            }
        }
        throw new ApiException(ProblemType.PRECONDITION_FAILED,
                "The resource has changed (current ETag " + current + "). Fetch it again and retry.");
    }
}
