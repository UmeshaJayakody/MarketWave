package com.marketwave.listing.application;

import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleAdRepository;
import com.marketwave.listing.domain.event.ListingPublished;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/** Work triggered by time or by other services rather than by the seller. */
@Service
public class ListingMaintenance {

    private static final Logger log = LoggerFactory.getLogger(ListingMaintenance.class);

    private final VehicleAdRepository ads;
    private final ListingEvents events;
    private final Clock clock;

    public ListingMaintenance(VehicleAdRepository ads, ListingEvents events, Clock clock) {
        this.ads = ads;
        this.events = events;
        this.clock = clock;
    }

    /** Daily: ads past their lifetime leave the listings until the seller renews them. */
    @Transactional
    public int expireDueAds() {
        List<VehicleAd> due = ads.findExpired(EnumSet.of(AdStatus.ACTIVE, AdStatus.PAUSED), clock.instant());
        for (VehicleAd ad : due) {
            boolean wasLive = ad.getStatus() == AdStatus.ACTIVE;
            ad.expire();
            if (wasLive) {
                events.unpublished(ad, "EXPIRED");
            }
        }
        if (!due.isEmpty()) {
            log.info("Expired {} ads", due.size());
        }
        return due.size();
    }

    /** identity-service suspended the owner: hide their live ads, remembering the system did it. */
    @Transactional
    public void ownerSuspended(UUID ownerId) {
        for (VehicleAd ad : ads.findByOwnerIdAndStatus(ownerId, AdStatus.ACTIVE)) {
            ad.pause(true);
            events.unpublished(ad, "OWNER_SUSPENDED");
        }
    }

    /** Suspension lifted: bring back exactly the ads the system paused (not ones the seller paused). */
    @Transactional
    public void ownerReactivated(UUID ownerId) {
        for (VehicleAd ad : ads.findByOwnerIdAndStatusAndPausedBySystemTrue(ownerId, AdStatus.PAUSED)) {
            if (ad.getExpiresAt() != null && ad.getExpiresAt().isAfter(clock.instant())) {
                ad.reactivate(clock.instant());
                events.published(ad, ListingPublished.REACTIVATED);
            }
        }
    }
}
