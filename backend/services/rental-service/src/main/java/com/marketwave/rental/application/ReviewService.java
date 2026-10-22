package com.marketwave.rental.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.RentalViews.ReportView;
import com.marketwave.rental.application.RentalViews.ReviewPage;
import com.marketwave.rental.application.RentalViews.ReviewView;
import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostRepository;
import com.marketwave.rental.domain.RentalBooking;
import com.marketwave.rental.domain.RentalBookingRepository;
import com.marketwave.rental.domain.RentalReview;
import com.marketwave.rental.domain.RentalReviewRepository;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.RentalVehicleRepository;
import com.marketwave.rental.domain.ReviewReport;
import com.marketwave.rental.domain.ReviewReportRepository;
import com.marketwave.rental.domain.event.RentalReviewPosted;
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
 * Reviews: a renter rates a rental once it's over (one per booking; writing again edits it),
 * the owner replies, anyone reports one, and moderators hide it or dismiss the report. Every
 * change recounts the vehicle's and the owner's ratings under the vehicle's row lock.
 */
@Service
public class ReviewService {

    private static final int PAGE_SIZE = 10;

    private final RentalVehicleRepository vehicles;
    private final HostRepository hosts;
    private final RentalBookingRepository bookings;
    private final RentalReviewRepository reviews;
    private final ReviewReportRepository reports;
    private final DomainEventPublisher events;
    private final Clock clock;

    public ReviewService(RentalVehicleRepository vehicles, HostRepository hosts, RentalBookingRepository bookings,
                         RentalReviewRepository reviews, ReviewReportRepository reports, DomainEventPublisher events,
                         Clock clock) {
        this.vehicles = vehicles;
        this.hosts = hosts;
        this.bookings = bookings;
        this.reviews = reviews;
        this.reports = reports;
        this.events = events;
        this.clock = clock;
    }

    /** A vehicle's reviews, newest first. */
    @Transactional(readOnly = true)
    public ReviewPage page(String slug, int page, AuthenticatedUser viewer) {
        RentalVehicle vehicle = vehicles.findBySlug(slug).filter(RentalVehicle::isVisible)
                .orElseThrow(() -> new NotFoundException("Vehicle", slug));
        Page<RentalReview> found = reviews.findByVehicleIdAndHiddenFalseOrderByCreatedAtDesc(vehicle.getId(),
                PageRequest.of(Math.max(0, page), PAGE_SIZE));
        UUID viewerId = viewer == null ? null : viewer.id();
        return new ReviewPage(found.stream().map(review -> ReviewView.of(review, vehicle.getTitle(), viewerId)).toList(),
                found.getNumber(), found.hasNext());
    }

    /** The renter's review of a rental that's over, or their change to it. */
    @Transactional
    public ReviewView write(AuthenticatedUser renter, UUID bookingId, int rating, String comment) {
        RentalBooking booking = bookings.findById(bookingId).filter(found -> found.getRenterId().equals(renter.id()))
                .orElseThrow(() -> new NotFoundException("Booking", bookingId));
        RentalVehicle vehicle = locked(booking.getVehicleId());
        var existing = reviews.findByBookingId(booking.getId());
        if (existing.isEmpty() && !booking.isReviewableOn(LocalDate.now(clock.withZone(RentalVehicle.ZONE)))) {
            throw new BusinessRuleException("NOT_YET", "You can review the rental once it's over");
        }
        if (existing.filter(RentalReview::isHidden).isPresent()) {
            throw new BusinessRuleException("REVIEW_HIDDEN", "Your review was taken down by a moderator");
        }
        RentalReview review = existing.orElseGet(() -> new RentalReview(booking, renter.displayName(), rating, comment));
        review.edit(rating, comment);
        reviews.saveAndFlush(review);
        recount(vehicle);
        if (existing.isEmpty()) {
            events.publish(Topics.RENTAL_EVENTS, new RentalReviewPosted(vehicle.getId(), review.getId(), vehicle.getOwnerId(),
                    vehicle.getTitle(), review.getAuthorName(), review.getRating(), review.getComment()));
        }
        return ReviewView.of(review, vehicle.getTitle(), renter.id());
    }

    /** The owner's answer under a review; empty removes it. */
    @Transactional
    public ReviewView reply(AuthenticatedUser owner, UUID reviewId, String text) {
        RentalReview review = reviews.findById(reviewId).orElseThrow(() -> new NotFoundException("Review", reviewId));
        RentalVehicle vehicle = vehicles.findById(review.getVehicleId()).filter(found -> found.isOwnedBy(owner.id()))
                .orElseThrow(() -> new NotFoundException("Review", reviewId));
        review.reply(text, clock.instant());
        return ReviewView.of(review, vehicle.getTitle(), owner.id());
    }

    @Transactional
    public void report(AuthenticatedUser reporter, UUID reviewId, ReviewReport.Reason reason, String note) {
        RentalReview review = reviews.findById(reviewId).filter(found -> !found.isHidden())
                .orElseThrow(() -> new NotFoundException("Review", reviewId));
        if (review.getAuthorId().equals(reporter.id())) {
            throw new BusinessRuleException("OWN_REVIEW", "You can change your own review instead");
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
                        vehicles.findById(review.getVehicleId()).stream().map(vehicle -> new ReportView(report.getId(),
                                review.getId(), vehicle.getTitle(), vehicle.getSlug(), review.getAuthorName(),
                                review.getRating(), review.getComment(), report.getReason().name(), report.getNote(),
                                report.getCreatedAt()))))
                .toList();
    }

    /** Takes the review down; every open report about it is closed with it. */
    @Transactional
    public void hide(UUID reviewId) {
        RentalReview review = reviews.findById(reviewId).orElseThrow(() -> new NotFoundException("Review", reviewId));
        RentalVehicle vehicle = locked(review.getVehicleId());
        review.hide();
        reports.findByReviewIdAndStatus(reviewId, ReviewReport.Status.OPEN)
                .forEach(report -> report.resolve(ReviewReport.Status.HIDDEN));
        reviews.flush();
        recount(vehicle);
    }

    @Transactional
    public void dismiss(UUID reportId) {
        reports.findById(reportId).orElseThrow(() -> new NotFoundException("Report", reportId))
                .resolve(ReviewReport.Status.DISMISSED);
    }

    /** The vehicle, its row locked first: reviews of one vehicle change its average one after another. */
    private RentalVehicle locked(UUID vehicleId) {
        return vehicles.lockById(vehicleId).flatMap(vehicles::findById)
                .orElseThrow(() -> new NotFoundException("Vehicle", vehicleId));
    }

    private void recount(RentalVehicle vehicle) {
        RentalReviewRepository.Summary forVehicle = reviews.summarizeVehicle(vehicle.getId());
        vehicle.rated(forVehicle.average() == null ? 0 : forVehicle.average(), forVehicle.count().intValue());
        // The owner's other vehicles may be reviewed at the same time: their average waits its turn too.
        Host host = hosts.lockById(vehicle.getHostId()).flatMap(hosts::findById).orElseThrow();
        RentalReviewRepository.Summary forHost = reviews.summarizeHost(host.getId());
        host.rated(forHost.average() == null ? 0 : forHost.average(), forHost.count().intValue());
    }
}
