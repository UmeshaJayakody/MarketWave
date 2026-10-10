package com.marketwave.listing.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.application.port.ViewCounter;
import com.marketwave.listing.domain.AdLikeRepository;
import com.marketwave.listing.domain.AdReport;
import com.marketwave.listing.domain.AdReportRepository;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleAdRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

/** Likes, views and abuse reports. */
@Service
public class EngagementService {

    private static final Logger log = LoggerFactory.getLogger(EngagementService.class);

    public record LikeState(boolean liked, int likeCount) {
    }

    private final VehicleAdRepository ads;
    private final AdLikeRepository likes;
    private final AdReportRepository reports;
    private final ViewCounter views;
    private final Clock clock;

    public EngagementService(VehicleAdRepository ads, AdLikeRepository likes, AdReportRepository reports,
                             ViewCounter views, Clock clock) {
        this.ads = ads;
        this.likes = likes;
        this.reports = reports;
        this.views = views;
        this.clock = clock;
    }

    /**
     * Idempotent: liking twice (double click, retry) is harmless. The insert uses
     * ON CONFLICT DO NOTHING, so even two concurrent requests count once.
     */
    @Transactional
    public LikeState like(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = liveAd(adId);
        if (!user.mayUseStore(ad.getStoreId())) {
            // A dealer website's customer saves that dealer's vehicles only.
            throw new NotFoundException("Ad", adId);
        }
        if (likes.insertIfAbsent(user.id(), adId, clock.instant()) == 1) {
            ads.changeLikeCount(adId, 1);
            return new LikeState(true, ad.getLikeCount() + 1);
        }
        return new LikeState(true, ad.getLikeCount());
    }

    @Transactional
    public LikeState unlike(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = ads.findById(adId).orElseThrow(() -> new NotFoundException("Ad", adId));
        if (likes.deleteByUserAndAd(user.id(), adId) == 1) {
            ads.changeLikeCount(adId, -1);
            return new LikeState(false, Math.max(0, ad.getLikeCount() - 1));
        }
        return new LikeState(false, ad.getLikeCount());
    }

    /** Cheap: one Redis call per page view, no database write. */
    public void recordView(UUID adId, String viewerKey) {
        views.record(adId, viewerKey);
    }

    /** Called by the scheduled job: moves counted views from Redis into Postgres in one transaction. */
    @Transactional
    public int flushViews() {
        Map<UUID, Long> pending = views.drain();
        pending.forEach((adId, count) -> ads.addViews(adId, Math.toIntExact(Math.min(count, Integer.MAX_VALUE))));
        if (!pending.isEmpty()) {
            log.debug("Flushed views for {} ads", pending.size());
        }
        return pending.size();
    }

    @Transactional
    public void report(AuthenticatedUser user, UUID adId, AdReport.Reason reason, String details) {
        VehicleAd ad = liveAd(adId);
        if (ad.isOwnedBy(user.id())) {
            throw new BusinessRuleException("CANNOT_REPORT_OWN_AD", "You cannot report your own ad");
        }
        if (reports.existsByAdIdAndReporterId(adId, user.id())) {
            throw new ConflictException("ALREADY_REPORTED", "You have already reported this ad. Our team is on it.");
        }
        reports.save(new AdReport(adId, user.id(), reason, details));
    }

    private VehicleAd liveAd(UUID adId) {
        VehicleAd ad = ads.findById(adId).orElseThrow(() -> new NotFoundException("Ad", adId));
        if (!ad.getStatus().isPubliclyVisible()) {
            throw new NotFoundException("Ad", adId);
        }
        return ad;
    }
}
