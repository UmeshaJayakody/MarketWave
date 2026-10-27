package com.marketwave.listing.application;

import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.ModerationDecisionRepository;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleAdRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SlotCoordinatorTest {

    private static final Instant NOW = Instant.parse("2026-07-07T08:00:00Z");

    private final VehicleAdRepository ads = mock(VehicleAdRepository.class);
    private final ListingEvents events = mock(ListingEvents.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private SlotCoordinator coordinator(ListingProperties.SlotPolicy policy) {
        return new SlotCoordinator(ads, mock(ModerationDecisionRepository.class), events,
                new ListingProperties(null, 0, 0, policy), clock);
    }

    @Test
    void adsStillWaitingForASlotAskAgain() {
        VehicleAd waiting = mock(VehicleAd.class);
        when(ads.findByStatusAndSubmittedAtBeforeOrderBySubmittedAt(eq(AdStatus.SUBMITTED), eq(NOW.minus(Duration.ofMinutes(2))), any(Limit.class)))
                .thenReturn(List.of(waiting));

        assertThat(coordinator(ListingProperties.SlotPolicy.SAGA).resendWaitingRequests()).isEqualTo(1);
        verify(events).submitted(waiting, false);
    }

    @Test
    void withoutTheSagaNothingWaits() {
        assertThat(coordinator(ListingProperties.SlotPolicy.AUTO).resendWaitingRequests()).isZero();
        verifyNoInteractions(ads);
        verify(events, never()).submitted(any(), any(Boolean.class));
    }
}
