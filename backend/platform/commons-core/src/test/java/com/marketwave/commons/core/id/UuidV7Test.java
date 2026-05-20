package com.marketwave.commons.core.id;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UuidV7Test {

    @Test
    void hasVersion7AndIetfVariant() {
        UUID id = UuidV7.generate();

        assertThat(id.version()).isEqualTo(7);
        assertThat(id.variant()).isEqualTo(2);
    }

    @Test
    void embedsCreationTimestamp() {
        long millis = Instant.parse("2026-05-19T10:15:30.123Z").toEpochMilli();

        UUID id = UuidV7.generate(millis);

        assertThat(UuidV7.timestampOf(id)).isEqualTo(Instant.ofEpochMilli(millis));
    }

    @RepeatedTest(20)
    void laterTimestampsSortAfterEarlierOnes() {
        UUID earlier = UuidV7.generate(1_000_000L);
        UUID later = UuidV7.generate(1_000_001L);

        assertThat(later.toString()).isGreaterThan(earlier.toString());
    }

    @Test
    void rejectsNonV7Uuid() {
        assertThatThrownBy(() -> UuidV7.timestampOf(UUID.randomUUID()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
