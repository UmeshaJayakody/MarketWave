package com.marketwave.notification.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PreferencesTest {

    private static final Instant NOW = Instant.parse("2026-06-29T08:00:00Z");
    private final UUID user = UUID.randomUUID();

    @ParameterizedTest(name = "{0}: in app {1}, email {2}")
    @CsvSource({
            "ACCOUNT, true, false",
            "LISTINGS, true, true",
            "SAVED_SEARCHES, true, true",
            "MESSAGES, false, true",
            "PAYMENTS, true, true",
            "AUCTIONS, true, true",
            "RESERVATIONS, true, true",
            "WANTED, true, true",
            "STATIONS, true, true",
            "RENTALS, true, true",
            "TRIPS, true, true"})
    void eachCategoryHasDefaults(Category category, boolean inApp, boolean email) {
        Preferences defaults = new Preferences(List.of());

        assertThat(defaults.inApp(category)).isEqualTo(inApp);
        assertThat(defaults.email(category)).isEqualTo(email);
    }

    @Test
    void choicesOverrideDefaults() {
        Preferences chosen = new Preferences(List.of(new Preference(user, Category.SAVED_SEARCHES, false, true, NOW)));

        assertThat(chosen.inApp(Category.SAVED_SEARCHES)).isFalse();
        assertThat(chosen.email(Category.SAVED_SEARCHES)).isTrue();
        assertThat(chosen.inApp(Category.LISTINGS)).isTrue();
    }

    @Test
    void channelsACategoryDoesNotLetYouChangeKeepTheirDefault() {
        Preference account = new Preference(user, Category.ACCOUNT, false, true, NOW);
        Preference messages = new Preference(user, Category.MESSAGES, true, false, NOW);

        assertThat(account.inApp()).isTrue();
        assertThat(account.email()).isFalse();
        assertThat(messages.inApp()).isFalse();
        assertThat(messages.email()).isFalse();
    }
}
