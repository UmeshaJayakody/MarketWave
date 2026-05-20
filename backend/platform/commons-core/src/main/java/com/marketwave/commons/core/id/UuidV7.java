package com.marketwave.commons.core.id;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * RFC 9562 version-7 UUIDs: a 48-bit Unix-millisecond timestamp followed by random bits.
 * <p>
 * Unlike random v4 UUIDs, v7 values sort by creation time, so B-tree primary-key indexes
 * stay append-mostly (fewer page splits, better cache locality) while IDs remain globally
 * unique and can be generated in the application before the row is inserted. That lets an
 * aggregate's ID go into an outbox event in the same transaction that creates it.
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {
    }

    public static UUID generate() {
        return generate(System.currentTimeMillis());
    }

    static UUID generate(long epochMillis) {
        byte[] random = new byte[10];
        RANDOM.nextBytes(random);

        long msb = (epochMillis & 0xFFFF_FFFF_FFFFL) << 16;      // 48-bit timestamp
        msb |= 0x7000L;                                           // version 7
        msb |= ((random[0] & 0x0FL) << 8) | (random[1] & 0xFFL);  // 12 bits rand_a

        long lsb = 0;
        for (int i = 2; i < 10; i++) {
            lsb = (lsb << 8) | (random[i] & 0xFFL);
        }
        lsb = (lsb & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L; // IETF variant

        return new UUID(msb, lsb);
    }

    /** The creation instant embedded in a v7 UUID (millisecond precision). */
    public static Instant timestampOf(UUID uuid) {
        if (uuid.version() != 7) {
            throw new IllegalArgumentException("Not a version 7 UUID: " + uuid);
        }
        return Instant.ofEpochMilli(uuid.getMostSignificantBits() >>> 16);
    }
}
