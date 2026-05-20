package com.marketwave.commons.core.text;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SlugsTest {

    @ParameterizedTest(name = "\"{0}\" -> \"{1}\"")
    @CsvSource(delimiter = ';', value = {
            "Toyota Prius 2018 – Hybrid;toyota-prius-2018-hybrid",
            "  Škoda Octavia  ;skoda-octavia",
            "BMW M3 (E46)!!;bmw-m3-e46",
            "---;''",
    })
    void slugifies(String input, String expected) {
        assertThat(Slugs.slugify(input)).isEqualTo(expected);
    }

    @Test
    void capsLength() {
        assertThat(Slugs.slugify("a".repeat(200))).hasSize(80);
    }

    @Test
    void uniqueSlugAppendsIdSuffix() {
        UUID id = UUID.fromString("0190a1b2-c3d4-7e5f-8a6b-7c8d9e0f1a2b");

        assertThat(Slugs.slugifyUnique("Honda Civic", id)).isEqualTo("honda-civic-0f1a2b");
    }

    @ParameterizedTest
    @ValueSource(strings = {"toyotalanka", "auto-hub-lk", "abc"})
    void acceptsValidHandles(String handle) {
        assertThat(Slugs.isValidHandle(handle)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab", "1cars", "cars-", "Cars", "my--cars", "cars_lk", "admin", "www"})
    void rejectsInvalidOrReservedHandles(String handle) {
        assertThat(Slugs.isValidHandle(handle)).isFalse();
    }
}
