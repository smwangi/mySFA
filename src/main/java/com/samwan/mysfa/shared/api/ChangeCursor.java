package com.samwan.mysfa.shared.api;

import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.UUID;

/**
 * Position in a change feed (ADR 0005, 0014): changes are read in {@code (changedAt, id)}
 * order, and the cursor is the last one returned. Opaque to clients: URL-safe base64 of the
 * time in epoch microseconds (the database's precision) and the 16 id bytes.
 */
public record ChangeCursor(Instant changedAt, UUID id) {

    public ChangeCursor {
        changedAt = changedAt.truncatedTo(ChronoUnit.MICROS);
    }

    public String encode() {
        long micros = ChronoUnit.MICROS.between(Instant.EPOCH, changedAt);
        ByteBuffer bytes = ByteBuffer.allocate(24).putLong(micros)
                .putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits());
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.array());
    }

    /** @throws ApiException 400 if the cursor was not produced by {@link #encode()} */
    public static ChangeCursor decode(String cursor) {
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(cursor);
            if (bytes.length != 24) {
                throw new IllegalArgumentException("wrong length");
            }
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            Instant at = Instant.EPOCH.plus(buffer.getLong(), ChronoUnit.MICROS);
            return new ChangeCursor(at, new UUID(buffer.getLong(), buffer.getLong()));
        } catch (IllegalArgumentException | java.time.DateTimeException | ArithmeticException e) {
            throw new ApiException(ProblemType.MALFORMED_REQUEST, "Invalid cursor.");
        }
    }
}
