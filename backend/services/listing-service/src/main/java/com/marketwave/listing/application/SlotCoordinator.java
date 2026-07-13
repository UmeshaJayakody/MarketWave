package com.marketwave.listing.application;

import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.ModerationDecision;
import com.marketwave.listing.domain.ModerationDecisionRepository;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleAdRepository;
import com.marketwave.listing.domain.event.ListingPublished;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * The listing side of the "post an ad" saga. A submitted ad needs a slot (free monthly
 * quota or a paid one). With {@code slot-policy: SAGA}, commerce-service decides
 * asynchronously and answers with SlotReserved / SlotRejected events; with AUTO, every
 * submission gets a slot at once. Both paths end in the same {@link #slotGranted}.
 */
@Service
public class SlotCoordinator {

    private static final Logger log = LoggerFactory.getLogger(SlotCoordinator.class);
    private static final Duration RESEND_AFTER = Duration.ofMinutes(2);

    private final VehicleAdRepository ads;
    private final ModerationDecisionRepository decisions;
    private final ListingEvents events;
    private final ListingProperties properties;
    private final Clock clock;

    public SlotCoordinator(VehicleAdRepository ads, ModerationDecisionRepository decisions, ListingEvents events,
                           ListingProperties properties, Clock clock) {
        this.ads = ads;
        this.decisions = decisions;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    /** Called in the submitting transaction, right after the ad entered SUBMITTED. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requestSlot(VehicleAd ad, boolean renewal) {
        events.submitted(ad, renewal);
        if (properties.slotPolicy() == ListingProperties.SlotPolicy.AUTO) {
            grant(ad);
        }
    }

    /**
     * SlotReserved from commerce-service: for a submitted ad, or for one that was waiting for
     * payment (the seller bought slots). Duplicate or late replies are ignored.
     */
    @Transactional
    public void slotGranted(UUID adId) {
        VehicleAd ad = ads.findWithMediaById(adId).orElse(null);
        if (ad == null || (ad.getStatus() != AdStatus.SUBMITTED && ad.getStatus() != AdStatus.PAYMENT_REQUIRED)) {
            log.info("Ignoring slot grant for ad {} in status {}", adId, ad == null ? "(deleted)" : ad.getStatus());
            return;
        }
        if (ad.getStatus() == AdStatus.PAYMENT_REQUIRED) {
            ad.slotPaidFor(clock.instant());
        }
        grant(ad);
    }

    /**
     * The saga's timeout: an ad still waiting for an answer after a couple of minutes (an event
     * lost, commerce-service down, or its request ignored as stale) asks again. Asking twice is
     * safe: commerce keeps one open reservation per ad and answers with the same decision.
     */
    @Transactional
    public int resendWaitingRequests() {
        if (properties.slotPolicy() != ListingProperties.SlotPolicy.SAGA) {
            return 0;
        }
        List<VehicleAd> waiting = ads.findByStatusAndSubmittedAtBeforeOrderBySubmittedAt(AdStatus.SUBMITTED,
                clock.instant().minus(RESEND_AFTER), Limit.of(100));
        waiting.forEach(ad -> events.submitted(ad, ad.getPublishedAt() != null));
        if (!waiting.isEmpty()) {
            log.info("Asked again for slots for {} ad(s) still waiting", waiting.size());
        }
        return waiting.size();
    }

    /** SlotRejected from commerce-service: the seller must buy a slot. */
    @Transactional
    public void slotDenied(UUID adId) {
        ads.findById(adId).filter(ad -> ad.getStatus() == AdStatus.SUBMITTED).ifPresent(VehicleAd::slotDenied);
    }

    private void grant(VehicleAd ad) {
        // Clean report + a seller with approved ads behind them: publish without a human.
        boolean autoApprove = ad.getModerationFlags().isEmpty();
        ad.slotGranted(autoApprove, clock.instant(), properties.adLifetime());
        if (ad.getStatus() == AdStatus.ACTIVE) {
            decisions.save(new ModerationDecision(ad.getId(), null, ModerationDecision.Action.AUTO_APPROVED, null, List.of()));
            events.published(ad, ListingPublished.AUTO_APPROVED);
        }
    }
}
