package com.marketwave.listing.application;

import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.ModerationDecision;
import com.marketwave.listing.domain.ModerationDecisionRepository;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleAdRepository;
import com.marketwave.listing.domain.event.ListingPublished;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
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

    /** SlotReserved from commerce-service. Duplicate or late replies are ignored. */
    @Transactional
    public void slotGranted(UUID adId) {
        VehicleAd ad = ads.findWithMediaById(adId).orElseThrow(() -> new NotFoundException("Ad", adId));
        if (ad.getStatus() != AdStatus.SUBMITTED) {
            log.info("Ignoring slot grant for ad {} in status {}", adId, ad.getStatus());
            return;
        }
        grant(ad);
    }

    /** SlotRejected from commerce-service: the seller must buy a slot. */
    @Transactional
    public void slotDenied(UUID adId) {
        VehicleAd ad = ads.findById(adId).orElseThrow(() -> new NotFoundException("Ad", adId));
        if (ad.getStatus() == AdStatus.SUBMITTED) {
            ad.slotDenied();
        }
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
