package com.marketwave.listing.application;

import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.paging.Cursor;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.listing.application.AdViews.OwnerAd;
import com.marketwave.listing.domain.AdReport;
import com.marketwave.listing.domain.AdReportRepository;
import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.ModerationDecision;
import com.marketwave.listing.domain.ModerationDecisionRepository;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleAdRepository;
import com.marketwave.listing.domain.event.ListingPublished;
import com.marketwave.listing.domain.moderation.ModerationPipeline;
import com.marketwave.listing.domain.moderation.ModerationReport;
import com.marketwave.listing.domain.moderation.ModerationSubject;
import com.marketwave.listing.domain.moderation.ScamSignal;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/** Automatic checks at submission time and the human review queue. */
@Service
public class ModerationService {

    public record QueueItem(OwnerAd ad, long openReports) {
    }

    /** {@code adTitle}, {@code adSlug} and {@code adStatus} are null once the ad is deleted. */
    public record ReportView(UUID id, UUID adId, String adTitle, String adSlug, String adStatus, String reason,
                             String details, String status, Instant createdAt) {
    }

    private final ModerationPipeline pipeline;
    private final VehicleAdRepository ads;
    private final ModerationDecisionRepository decisions;
    private final AdReportRepository reports;
    private final ListingEvents events;
    private final TaxonomyService taxonomy;
    private final MediaProperties media;
    private final ListingProperties properties;
    private final Clock clock;

    public ModerationService(ModerationPipeline pipeline, VehicleAdRepository ads, ModerationDecisionRepository decisions,
                             AdReportRepository reports, ListingEvents events, TaxonomyService taxonomy,
                             MediaProperties media, ListingProperties properties, Clock clock) {
        this.pipeline = pipeline;
        this.ads = ads;
        this.decisions = decisions;
        this.reports = reports;
        this.events = events;
        this.taxonomy = taxonomy;
        this.media = media;
        this.properties = properties;
        this.clock = clock;
    }

    /** Runs the automatic checks and records what they found. Called within the caller's transaction. */
    @Transactional
    public ModerationReport screen(VehicleAd ad) {
        return screen(ad, null);
    }

    /** @param scamSignal the AI scam check's answer, gathered before the transaction, or null */
    @Transactional
    public ModerationReport screen(VehicleAd ad, ScamSignal scamSignal) {
        long approvedAds = ads.countByOwnerIdAndStatusIn(ad.getOwnerId(),
                EnumSet.of(AdStatus.ACTIVE, AdStatus.PAUSED, AdStatus.SOLD, AdStatus.EXPIRED));
        boolean similar = ads.existsSimilar(ad.getOwnerId(), ad.getId(), ad.getModelId(), ad.getManufactureYear(),
                ad.getPrice());
        ModerationReport report = pipeline.evaluate(new ModerationSubject(ad.getTitle(), ad.getDescription(),
                ad.getCategoryId(), ad.getManufactureYear(), ad.getPrice(), ad.getCurrency(), approvedAds, similar,
                scamSignal));
        if (report.blocked()) {
            decisions.save(new ModerationDecision(ad.getId(), null, ModerationDecision.Action.AUTO_REJECTED,
                    report.summary(), report.findingCodes()));
        } else if (!report.isClean()) {
            // The findings' explanations go with the flag, so the moderator sees why (the AI check's reason too).
            decisions.save(new ModerationDecision(ad.getId(), null, ModerationDecision.Action.AUTO_FLAGGED,
                    report.summary(), report.findingCodes()));
        }
        return report;
    }

    /** Oldest first, so nobody waits longer than necessary. */
    @Transactional(readOnly = true)
    public CursorPage<QueueItem> queue(String cursor, int limit) {
        Specification<VehicleAd> spec = (root, query, cb) -> cb.equal(root.get("status"), AdStatus.PENDING_REVIEW);
        if (cursor != null && !cursor.isBlank()) {
            Cursor after = Cursor.decode(cursor);
            Instant submittedAt = Instant.parse(after.sortValue());
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.greaterThan(root.<Instant>get("submittedAt"), submittedAt),
                    cb.and(cb.equal(root.get("submittedAt"), submittedAt), cb.greaterThan(root.<UUID>get("id"), after.id()))));
        }
        List<VehicleAd> rows = ads.findAll(spec,
                PageRequest.of(0, limit + 1, Sort.by("submittedAt").ascending().and(Sort.by("id").ascending()))).getContent();
        var names = taxonomy.names();
        return CursorPage.of(rows, limit, ad -> new Cursor(ad.getSubmittedAt().toString(), ad.getId()))
                .map(ad -> new QueueItem(AdViews.owner(ad, names, media),
                        reports.countByAdIdAndStatus(ad.getId(), AdReport.Status.OPEN)));
    }

    @Transactional
    public OwnerAd approve(UUID moderatorId, UUID adId) {
        VehicleAd ad = load(adId);
        ad.approve(clock.instant(), properties.adLifetime());
        decisions.save(new ModerationDecision(adId, moderatorId, ModerationDecision.Action.APPROVED, null, List.of()));
        events.published(ad, ListingPublished.APPROVED);
        return AdViews.owner(ad, taxonomy.names(), media);
    }

    @Transactional
    public OwnerAd reject(UUID moderatorId, UUID adId, String reason) {
        VehicleAd ad = load(adId);
        ad.reject(reason);
        decisions.save(new ModerationDecision(adId, moderatorId, ModerationDecision.Action.REJECTED, reason, List.of()));
        events.rejected(ad, reason);
        return AdViews.owner(ad, taxonomy.names(), media);
    }

    /** Takedown of any ad (scam reports, policy violations). */
    @Transactional
    public OwnerAd remove(UUID moderatorId, UUID adId, String reason) {
        VehicleAd ad = load(adId);
        AdStatus previous = ad.getStatus();
        ad.remove(reason);
        decisions.save(new ModerationDecision(adId, moderatorId, ModerationDecision.Action.REMOVED, reason, List.of()));
        events.takenDown(ad, previous, reason);
        return AdViews.owner(ad, taxonomy.names(), media);
    }

    @Transactional(readOnly = true)
    public List<ReportView> openReports(int limit) {
        return reports.findByStatusOrderByCreatedAt(AdReport.Status.OPEN, PageRequest.of(0, limit)).stream()
                .map(report -> {
                    VehicleAd ad = ads.findById(report.getAdId()).orElse(null);
                    return new ReportView(report.getId(), report.getAdId(), ad == null ? null : ad.getTitle(),
                            ad == null ? null : ad.getSlug(), ad == null ? null : ad.getStatus().name(),
                            report.getReason().name(), report.getDetails(), report.getStatus().name(), report.getCreatedAt());
                })
                .toList();
    }

    @Transactional
    public void closeReport(UUID moderatorId, UUID reportId, boolean actionTaken, String resolution) {
        AdReport report = reports.findById(reportId).orElseThrow(() -> new NotFoundException("Report", reportId));
        report.close(moderatorId, actionTaken, resolution);
    }

    private VehicleAd load(UUID adId) {
        return ads.findWithMediaById(adId).orElseThrow(() -> new NotFoundException("Ad", adId));
    }
}
