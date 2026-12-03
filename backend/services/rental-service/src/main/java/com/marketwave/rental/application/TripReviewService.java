package com.marketwave.rental.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.RentalViews.ReportView;
import com.marketwave.rental.application.RentalViews.ReviewPage;
import com.marketwave.rental.application.RentalViews.ReviewView;
import com.marketwave.rental.domain.RentalReviewRepository;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.ReviewReport;
import com.marketwave.rental.domain.ReviewReportRepository;
import com.marketwave.rental.domain.TripBus;
import com.marketwave.rental.domain.TripBusRepository;
import com.marketwave.rental.domain.TripRequest;
import com.marketwave.rental.domain.TripRequestRepository;
import com.marketwave.rental.domain.TripReview;
import com.marketwave.rental.domain.TripReviewRepository;
import com.marketwave.rental.domain.event.TripReviewPosted;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Reviews of a bus and its crew, by the traveller once the trip is over (one per trip; writing
 * again edits it). Like rental reviews: the operator replies, anyone reports one, moderators
 * hide it. Every change recounts the bus's rating under its row lock, then the operator's.
 */
@Service
public class TripReviewService {

    private static final int PAGE_SIZE = 10;

    private final TripBusRepository buses;
    private final TripRequestRepository requests;
    private final TripReviewRepository reviews;
    private final ReviewReportRepository reports;
    private final HostRatings hostRatings;
    private final DomainEventPublisher events;
    private final Clock clock;

    public TripReviewService(TripBusRepository buses, TripRequestRepository requests, TripReviewRepository reviews,
                             ReviewReportRepository reports, HostRatings hostRatings, DomainEventPublisher events, Clock clock) {
        this.buses = buses;
        this.requests = requests;
        this.reviews = reviews;
        this.reports = reports;
        this.hostRatings = hostRatings;
        this.events = events;
        this.clock = clock;
    }

    /** A bus's reviews, newest first. */
    @Transactional(readOnly = true)
    public ReviewPage page(String slug, int page, AuthenticatedUser viewer) {
        TripBus bus = buses.findBySlug(slug).filter(TripBus::isVisible).orElseThrow(() -> new NotFoundException("Bus", slug));
        Page<TripReview> found = reviews.findByBusIdAndHiddenFalseOrderByCreatedAtDesc(bus.getId(),
                PageRequest.of(Math.max(0, page), PAGE_SIZE));
        UUID viewerId = viewer == null ? null : viewer.id();
        return new ReviewPage(found.stream().map(review -> TripViews.review(review, bus.getName(), viewerId)).toList(),
                found.getNumber(), found.hasNext());
    }

    /** The traveller's review of a trip that's over, or their change to it. */
    @Transactional
    public ReviewView write(AuthenticatedUser traveller, UUID requestId, int rating, String comment) {
        TripRequest request = requests.findById(requestId).filter(found -> found.getTravellerId().equals(traveller.id()))
                .orElseThrow(() -> new NotFoundException("Request", requestId));
        TripBus bus = locked(request.getBusId());
        var existing = reviews.findByRequestId(request.getId());
        if (existing.isEmpty() && !request.isReviewableOn(LocalDate.now(clock.withZone(RentalVehicle.ZONE)))) {
            throw new BusinessRuleException("NOT_YET", "You can review the bus once the trip is over");
        }
        if (existing.filter(TripReview::isHidden).isPresent()) {
            throw new BusinessRuleException("REVIEW_HIDDEN", "Your review was taken down by a moderator");
        }
        TripReview review = existing.orElseGet(() -> new TripReview(request, traveller.displayName(), rating, comment));
        review.edit(rating, comment);
        reviews.saveAndFlush(review);
        recount(bus);
        if (existing.isEmpty()) {
            events.publish(Topics.RENTAL_EVENTS, new TripReviewPosted(bus.getId(), review.getId(), bus.getOwnerId(), bus.getName(),
                    review.getAuthorName(), review.getRating(), review.getComment()));
        }
        return TripViews.review(review, bus.getName(), traveller.id());
    }

    /** The operator's answer under a review; empty removes it. */
    @Transactional
    public ReviewView reply(AuthenticatedUser owner, UUID reviewId, String text) {
        TripReview review = reviews.findById(reviewId).orElseThrow(() -> new NotFoundException("Review", reviewId));
        TripBus bus = buses.findById(review.getBusId()).filter(found -> found.isOwnedBy(owner.id()))
                .orElseThrow(() -> new NotFoundException("Review", reviewId));
        review.reply(text, clock.instant());
        return TripViews.review(review, bus.getName(), owner.id());
    }

    @Transactional
    public void report(AuthenticatedUser reporter, UUID reviewId, ReviewReport.Reason reason, String note) {
        TripReview review = reviews.findById(reviewId).filter(found -> !found.isHidden())
                .orElseThrow(() -> new NotFoundException("Review", reviewId));
        if (review.getAuthorId().equals(reporter.id())) {
            throw new BusinessRuleException("OWN_REVIEW", "You can change your own review instead");
        }
        if (reports.existsByReviewIdAndReporterId(reviewId, reporter.id())) {
            throw new ConflictException("ALREADY_REPORTED", "You already reported this review");
        }
        reports.save(new ReviewReport(ReviewReport.Subject.BUS, reviewId, reporter.id(),
                reason == null ? ReviewReport.Reason.OTHER : reason, note));
    }

    // ── Moderators ──────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ReportView> openReports() {
        return reports.findBySubjectAndStatusOrderByCreatedAtAsc(ReviewReport.Subject.BUS, ReviewReport.Status.OPEN,
                        Limit.of(100)).stream()
                .flatMap(report -> reviews.findById(report.getReviewId()).stream().flatMap(review ->
                        buses.findById(review.getBusId()).stream().map(bus -> new ReportView(report.getId(), review.getId(),
                                bus.getName(), bus.getSlug(), review.getAuthorName(), review.getRating(), review.getComment(),
                                report.getReason().name(), report.getNote(), report.getCreatedAt(), report.getSubject().name()))))
                .toList();
    }

    /** Takes the review down; every open report about it is closed with it. */
    @Transactional
    public void hide(UUID reviewId) {
        TripReview review = reviews.findById(reviewId).orElseThrow(() -> new NotFoundException("Review", reviewId));
        TripBus bus = locked(review.getBusId());
        review.hide();
        reports.findByReviewIdAndStatus(reviewId, ReviewReport.Status.OPEN)
                .forEach(report -> report.resolve(ReviewReport.Status.HIDDEN));
        reviews.flush();
        recount(bus);
    }

    /** The bus, its row locked first: reviews of one bus change its average one after another. */
    private TripBus locked(UUID busId) {
        return buses.lockById(busId).flatMap(buses::findById).orElseThrow(() -> new NotFoundException("Bus", busId));
    }

    private void recount(TripBus bus) {
        RentalReviewRepository.Summary summary = reviews.summarizeBus(bus.getId());
        bus.rated(summary.average() == null ? 0 : summary.average(), summary.count().intValue());
        hostRatings.recount(bus.getHostId());
    }
}
