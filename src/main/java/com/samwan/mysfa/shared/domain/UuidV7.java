package com.samwan.mysfa.shared.domain;

import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.UUID;

/**
 * Generates RFC 9562 version 7 UUIDs: a 48-bit Unix-millisecond timestamp followed by random
 * bits. They sort roughly by creation time, which keeps B-tree indexes compact, unlike random
 * v4 UUIDs. Ids created within the same millisecond are ordered randomly among themselves.
 * See ADR 0004.
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {
    }

    public static UUID next() {
        return at(System.currentTimeMillis());
    }

    /** A version 7 UUID for the given time, e.g. for records whose creation time is known. */
    public static UUID at(long epochMillis) {
        byte[] random = new byte[10];
        RANDOM.nextBytes(random);
        long msb = (epochMillis & 0xFFFF_FFFF_FFFFL) << 16     // unix_ts_ms (48 bits)
                | 0x7000L                                      // version 7
                | (random[0] & 0x0FL) << 8 | (random[1] & 0xFFL); // rand_a (12 bits)
        long lsb = 0x8000_0000_0000_0000L                      // variant 0b10
                | (ByteBuffer.wrap(random, 2, 8).getLong() & 0x3FFF_FFFF_FFFF_FFFFL); // rand_b (62 bits)
        return new UUID(msb, lsb);
    }

    /** The millisecond timestamp embedded in a version 7 UUID. */
    public static long timestampOf(UUID uuid) {
        if (uuid.version() != 7) {
            throw new IllegalArgumentException("Not a version 7 UUID: " + uuid);
        }
        return uuid.getMostSignificantBits() >>> 16;
    }
}
