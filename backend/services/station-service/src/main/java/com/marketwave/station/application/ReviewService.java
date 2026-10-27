package com.marketwave.station.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.station.application.StationViews.ReportView;
import com.marketwave.station.application.StationViews.ReviewPage;
import com.marketwave.station.application.StationViews.ReviewView;
import com.marketwave.station.domain.Review;
import com.marketwave.station.domain.ReviewReport;
import com.marketwave.station.domain.ReviewReportRepository;
import com.marketwave.station.domain.ReviewRepository;
import com.marketwave.station.domain.Station;
import com.marketwave.station.domain.StationRepository;
import com.marketwave.station.domain.event.ReviewPosted;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Stars and words, one review per person per station (writing again edits it); the owner
 * replies; anyone reports one, and moderators hide it or dismiss the report. The station's
 * average is recounted from the shown reviews after every change, so it never drifts.
 */
@Service
public class ReviewService {

    private static final int PAGE_SIZE = 10;

    private final StationRepository stations;
    private final ReviewRepository reviews;
    private final ReviewReportRepository reports;
    private final DomainEventPublisher events;
    private final Clock clock;

    public ReviewService(StationRepository stations, ReviewRepository reviews, ReviewReportRepository reports,
                         DomainEventPublisher events, Clock clock) {
        this.stations = stations;
        this.reviews = reviews;
        this.reports = reports;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ReviewPage page(String slug, int page, AuthenticatedUser viewer) {
        Station station = stations.findBySlug(slug).filter(Station::isVisible)
                .orElseThrow(() -> new NotFoundException("Station", slug));
        UUID viewerId = viewer == null ? null : viewer.id();
        Page<Review> found = reviews.findByStationIdAndHiddenFalseOrderByCreatedAtDesc(station.getId(),
                PageRequest.of(Math.max(0, page), PAGE_SIZE));
        ReviewView mine = viewer == null ? null : reviews.findByStationIdAndAuthorId(station.getId(), viewer.id())
                .filter(review -> !review.isHidden()).map(review -> ReviewView.of(review, viewerId)).orElse(null);
        return new ReviewPage(found.stream().map(review -> ReviewView.of(review, viewerId)).toList(), found.getNumber(),
                found.hasNext(), mine);
    }

    /** Writes the person's review, or changes the one they wrote. */
    @Transactional
    public ReviewView write(AuthenticatedUser author, UUID stationId, int rating, String comment) {
        Station station = locked(stationId).filter(Station::isVisible)
                .orElseThrow(() -> new NotFoundException("Station", stationId));
        if (station.isOwnedBy(author.id())) {
            throw new BusinessRuleException("OWN_STATION", "You can't review your own station");
        }
        if (!author.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to write reviews");
        }
        var existing = reviews.findByStationIdAndAuthorId(stationId, author.id());
        if (existing.filter(Review::isHidden).isPresent()) {
            throw new BusinessRuleException("REVIEW_HIDDEN", "Your review was taken down by a moderator");
        }
        Review review = existing.orElseGet(() -> new Review(stationId, author.id(), author.displayName(), rating, comment));
        review.edit(rating, comment);
        boolean isNew = existing.isEmpty();
        reviews.saveAndFlush(review);
        recount(station);
        if (isNew) {
            events.publish(Topics.STATION_EVENTS, new ReviewPosted(station.getId(), review.getId(), station.getOwnerId(),
                    station.getName(), review.getAuthorName(), review.getRating(), review.getComment()));
        }
        return ReviewView.of(review, author.id());
    }

    @Transactional
    public void deleteMine(AuthenticatedUser author, UUID stationId) {
        Station station = locked(stationId).orElseThrow(() -> new NotFoundException("Station", stationId));
        Review review = reviews.findByStationIdAndAuthorId(stationId, author.id())
                .orElseThrow(() -> new NotFoundException("Review", stationId));
        reviews.delete(review);
        reviews.flush();
        recount(station);
    }

    /** The owner's answer under a review; empty removes it. */
    @Transactional
    public ReviewView reply(AuthenticatedUser owner, UUID stationId, UUID reviewId, String text) {
        Station station = stations.findById(stationId).filter(found -> found.isOwnedBy(owner.id()))
                .orElseThrow(() -> new NotFoundException("Station", stationId));
        Review review = reviews.findById(reviewId).filter(found -> found.getStationId().equals(station.getId()))
                .orElseThrow(() -> new NotFoundException("Review", reviewId));
        review.reply(text, clock.instant());
        return ReviewView.of(review, owner.id());
    }

    @Transactional
    public void report(AuthenticatedUser reporter, UUID reviewId, ReviewReport.Reason reason, String note) {
        Review review = reviews.findById(reviewId).filter(found -> !found.isHidden())
                .orElseThrow(() -> new NotFoundException("Review", reviewId));
        if (review.getAuthorId().equals(reporter.id())) {
            throw new BusinessRuleException("OWN_REVIEW", "You can delete your own review instead");
        }
        if (reports.existsByReviewIdAndReporterId(reviewId, reporter.id())) {
            throw new ConflictException("ALREADY_REPORTED", "You already reported this review");
        }
        reports.save(new ReviewReport(reviewId, reporter.id(), reason == null ? ReviewReport.Reason.OTHER : reason, note));
    }

    // ── Moderators ──────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ReportView> openReports() {
        return reports.findByStatusOrderByCreatedAtAsc(ReviewReport.Status.OPEN, Limit.of(100)).stream()
                .flatMap(report -> reviews.findById(report.getReviewId()).stream().flatMap(review ->
                        stations.findById(review.getStationId()).stream().map(station -> new ReportView(report.getId(),
                                review.getId(), station.getName(), station.getSlug(), review.getAuthorName(),
                                review.getRating(), review.getComment(), report.getReason().name(), report.getNote(),
                                report.getCreatedAt()))))
                .toList();
    }

    /** Takes the review down; every open report about it is closed with it. */
    @Transactional
    public void hide(UUID reviewId) {
        Review review = reviews.findById(reviewId).orElseThrow(() -> new NotFoundException("Review", reviewId));
        Station station = locked(review.getStationId())
                .orElseThrow(() -> new NotFoundException("Station", review.getStationId()));
        review.hide();
        reports.findByReviewIdAndStatus(reviewId, ReviewReport.Status.OPEN)
                .forEach(report -> report.resolve(ReviewReport.Status.HIDDEN));
        reviews.flush();
        recount(station);
    }

    @Transactional
    public void dismiss(UUID reportId) {
        reports.findById(reportId).orElseThrow(() -> new NotFoundException("Report", reportId))
                .resolve(ReviewReport.Status.DISMISSED);
    }

    /**
     * The station, its row locked first: reviews of one station change its average one after
     * another, each counting the ones committed before it.
     */
    private Optional<Station> locked(UUID stationId) {
        return stations.lockById(stationId).flatMap(stations::findById);
    }

    private void recount(Station station) {
        ReviewRepository.Summary summary = reviews.summarize(station.getId());
        station.rated(summary.average() == null ? 0 : summary.average(), summary.count().intValue());
    }
}
