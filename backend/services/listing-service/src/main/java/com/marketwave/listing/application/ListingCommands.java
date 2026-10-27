package com.marketwave.listing.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.commons.security.Roles;
import com.marketwave.listing.application.AdViews.OwnerAd;
import com.marketwave.listing.application.port.StoreDirectory;
import com.marketwave.listing.domain.AdContent;
import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleAdRepository;
import com.marketwave.listing.domain.event.ListingPublished;
import com.marketwave.listing.domain.moderation.ModerationReport;
import com.marketwave.listing.domain.moderation.ScamSignal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

/** What a seller does with their own ads. Every method checks ownership first. */
@Service
public class ListingCommands {

    private final VehicleAdRepository ads;
    private final TaxonomyService taxonomy;
    private final ModerationService moderation;
    private final SlotCoordinator slots;
    private final ListingEvents events;
    private final MediaProperties media;
    private final StoreDirectory stores;
    private final Clock clock;

    public ListingCommands(VehicleAdRepository ads, TaxonomyService taxonomy, ModerationService moderation,
                           SlotCoordinator slots, ListingEvents events, MediaProperties media, StoreDirectory stores,
                           Clock clock) {
        this.ads = ads;
        this.taxonomy = taxonomy;
        this.moderation = moderation;
        this.slots = slots;
        this.events = events;
        this.media = media;
        this.stores = stores;
        this.clock = clock;
    }

    @Transactional
    public OwnerAd create(AuthenticatedUser user, AdContent content, UUID storeId) {
        if (!user.hasRole(Roles.SELLER)) {
            throw new ForbiddenException("SELLER_ROLE_REQUIRED", "Switch on selling in your account to post ads");
        }
        // Checked against the local copy of store memberships: no call to site-service.
        if (storeId != null && !stores.canPostAds(storeId, user.id())) {
            throw new ForbiddenException("STORE_ACCESS_DENIED", "Only the store's owner and managers can post ads for it");
        }
        taxonomy.validate(content.categoryId(), content.brandId(), content.modelId(), content.bodyTypeId());
        VehicleAd ad = ads.save(VehicleAd.draft(user.id(), storeId, content));
        return view(ad);
    }

    /**
     * Saves changes. {@code expectedVersion} (from the editor's If-Match header) turns a
     * stale save into a clear 409 instead of silently overwriting someone else's edit.
     * Editing a live ad re-runs the checks: blocked content is refused, flagged content
     * takes the ad offline until a moderator has looked at it.
     */
    @Transactional
    public OwnerAd update(AuthenticatedUser user, UUID adId, AdContent content, Long expectedVersion) {
        VehicleAd ad = loadOwned(user, adId);
        if (expectedVersion != null && !expectedVersion.equals(ad.getVersion())) {
            throw new ConflictException("STALE_VERSION", "This ad was changed elsewhere. Reload to see the latest version.",
                    Map.of("currentVersion", ad.getVersion()));
        }
        taxonomy.validate(content.categoryId(), content.brandId(), content.modelId(), content.bodyTypeId());
        boolean wasLive = ad.getStatus() == AdStatus.ACTIVE;
        ad.update(content);

        if (wasLive) {
            ModerationReport report = moderation.screen(ad);
            if (report.blocked()) {
                throw new BusinessRuleException("CONTENT_NOT_ALLOWED", report.summary());
            }
            if (!report.isClean()) {
                ad.sendBackToReview(report);
                events.unpublished(ad, "EDIT_NEEDS_REVIEW");
                return view(ad);
            }
        }
        events.updatedIfLive(ad);
        return view(ad);
    }

    /** Submit a draft (or renew an expired ad). Requires a verified email to keep throwaway accounts out. */
    @Transactional
    public OwnerAd submit(AuthenticatedUser user, UUID adId) {
        return submit(user, adId, null);
    }

    /** @param scamSignal what the AI scam check said (see {@link AdSubmission}), or null */
    @Transactional
    public OwnerAd submit(AuthenticatedUser user, UUID adId, ScamSignal scamSignal) {
        if (!user.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address before publishing ads");
        }
        VehicleAd ad = loadOwned(user, adId);
        if (ad.getStatus() == AdStatus.EXPIRED) {
            // Content was approved before and has not changed: only a new slot is needed.
            ad.renew(clock.instant());
            slots.requestSlot(ad, true);
            return view(ad);
        }
        ModerationReport report = moderation.screen(ad, scamSignal);
        ad.submit(report, clock.instant());
        if (ad.getStatus() == AdStatus.SUBMITTED) {
            slots.requestSlot(ad, false);
        }
        return view(ad);
    }

    @Transactional
    public OwnerAd withdraw(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = loadOwned(user, adId);
        AdStatus previous = ad.getStatus();
        ad.withdraw();
        if (previous == AdStatus.SUBMITTED || previous == AdStatus.PENDING_REVIEW || previous == AdStatus.PAYMENT_REQUIRED) {
            // A slot may be held for it, or it may be waiting for one; let commerce release it.
            events.removed(ad, previous, "WITHDRAWN");
        }
        return view(ad);
    }

    @Transactional
    public OwnerAd pause(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = loadOwned(user, adId);
        ad.pause(false);
        events.unpublished(ad, "PAUSED");
        return view(ad);
    }

    @Transactional
    public OwnerAd reactivate(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = loadOwned(user, adId);
        ad.reactivate(clock.instant());
        events.published(ad, ListingPublished.RESUMED);
        return view(ad);
    }

    @Transactional
    public OwnerAd markSold(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = loadOwned(user, adId);
        ad.markSold(clock.instant());
        events.unpublished(ad, "SOLD");
        return view(ad);
    }

    @Transactional
    public void delete(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = loadOwned(user, adId);
        AdStatus previous = ad.getStatus();
        ad.remove("Deleted by the seller");
        events.removed(ad, previous, "OWNER_DELETED");
    }

    VehicleAd loadOwned(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = ads.findWithMediaById(adId).orElseThrow(() -> new NotFoundException("Ad", adId));
        if (!ad.isOwnedBy(user.id())) {
            // Same answer as "does not exist": do not reveal other people's drafts.
            throw new NotFoundException("Ad", adId);
        }
        if (ad.getStatus() == AdStatus.REMOVED) {
            throw new NotFoundException("Ad", adId);
        }
        return ad;
    }

    private OwnerAd view(VehicleAd ad) {
        return AdViews.owner(ad, taxonomy.names(), media);
    }
}
