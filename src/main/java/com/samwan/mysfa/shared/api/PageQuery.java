package com.samwan.mysfa.shared.api;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.UUID;

/**
 * A request for one page of a cursor-paginated list (ADR 0005): at most {@code limit} items
 * whose id is greater than {@code after}. Ids are UUIDv7, so id order is creation order.
 *
 * @param limit 1..{@value #MAX_LIMIT}
 * @param after exclusive lower bound, or null for the first page
 */
public record PageQuery(int limit, UUID after) {

    public static final int DEFAULT_LIMIT = 50;
    public static final int MAX_LIMIT = 100;

    public PageQuery {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new ApiException(ProblemType.MALFORMED_REQUEST, "limit must be between 1 and " + MAX_LIMIT + ".");
        }
    }

    /** Builds a query from the raw {@code limit} and {@code cursor} request parameters. */
    public static PageQuery of(Integer limit, String cursor) {
        return new PageQuery(limit == null ? DEFAULT_LIMIT : limit, cursor == null || cursor.isBlank() ? null : decode(cursor));
    }

    /** Opaque cursor for "items after this id": URL-safe base64 of the 16 UUID bytes. */
    public static String encode(UUID id) {
        ByteBuffer bytes = ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits());
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.array());
    }

    static UUID decode(String cursor) {
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(cursor);
            if (bytes.length != 16) {
                throw new IllegalArgumentException("wrong length");
            }
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            return new UUID(buffer.getLong(), buffer.getLong());
        } catch (IllegalArgumentException e) {
            throw new ApiException(ProblemType.MALFORMED_REQUEST, "Invalid cursor.");
        }
    }

    /** How many rows to fetch: one extra reveals whether a next page exists. */
    public int fetchSize() {
        return limit + 1;
    }
}
