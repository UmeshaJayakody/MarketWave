package com.marketwave.listing.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class AdStatusTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "DRAFT, SUBMITTED", "DRAFT, REJECTED",
            "SUBMITTED, PENDING_REVIEW", "SUBMITTED, ACTIVE", "SUBMITTED, PAYMENT_REQUIRED",
            "PAYMENT_REQUIRED, SUBMITTED",
            "PENDING_REVIEW, ACTIVE", "PENDING_REVIEW, REJECTED",
            "ACTIVE, PAUSED", "ACTIVE, SOLD", "ACTIVE, EXPIRED", "ACTIVE, PENDING_REVIEW",
            "PAUSED, ACTIVE", "EXPIRED, SUBMITTED", "REJECTED, SUBMITTED",
    })
    void allowsTheLifecycleMoves(AdStatus from, AdStatus to) {
        assertThat(from.canTransitionTo(to)).isTrue();
    }

    @ParameterizedTest(name = "{0} -/-> {1}")
    @CsvSource({
            "DRAFT, ACTIVE",            // never live without submission and a slot
            "REJECTED, ACTIVE",         // a rejected ad needs another review
            "SOLD, ACTIVE",
            "EXPIRED, ACTIVE",          // renewing needs a slot again
            "PAYMENT_REQUIRED, ACTIVE",
            "PENDING_REVIEW, SOLD",
    })
    void forbidsShortcuts(AdStatus from, AdStatus to) {
        assertThat(from.canTransitionTo(to)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = AdStatus.class, names = "REMOVED", mode = EnumSource.Mode.EXCLUDE)
    void everyStateExceptRemovedCanBeRemoved(AdStatus status) {
        assertThat(status.canTransitionTo(AdStatus.REMOVED)).isTrue();
    }

    @Test
    void removedIsTerminal() {
        assertThat(Arrays.stream(AdStatus.values()).filter(AdStatus.REMOVED::canTransitionTo)).isEmpty();
    }

    @Test
    void onlyActiveAdsAreLiveButSoldAdsStayVisible() {
        assertThat(Arrays.stream(AdStatus.values()).filter(AdStatus::isLive)).containsExactly(AdStatus.ACTIVE);
        assertThat(Arrays.stream(AdStatus.values()).filter(AdStatus::isPubliclyVisible))
                .containsExactly(AdStatus.ACTIVE, AdStatus.SOLD);
    }
}
