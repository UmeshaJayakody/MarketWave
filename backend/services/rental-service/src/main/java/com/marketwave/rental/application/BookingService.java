package com.marketwave.rental.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.RentalViews.BookingView;
import com.marketwave.rental.application.RentalViews.QuoteView;
import com.marketwave.rental.domain.BlockRepository;
import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostRepository;
import com.marketwave.rental.domain.RentalBooking;
import com.marketwave.rental.domain.RentalBookingRepository;
import com.marketwave.rental.domain.RentalReviewRepository;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.RentalVehicleRepository;
import com.marketwave.rental.domain.event.DepositRecorded;
import com.marketwave.rental.domain.event.RentalAccepted;
import com.marketwave.rental.domain.event.RentalCancelled;
import com.marketwave.rental.domain.event.RentalCompleted;
import com.marketwave.rental.domain.event.RentalDeclined;
import com.marketwave.rental.domain.event.RentalRequested;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Bookings: a renter asks for days with or without a driver; the owner accepts or declines.
 * Accepting locks the vehicle's row and refuses days that overlap an accepted booking or the
 * owner's blocked days, so two renters never get the same day. Requests don't hold days.
 */
@Service
public class BookingService {

    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9_-]{8,100}$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9 ()-]{7,30}$");
    private static final List<RentalBooking.Status> OPEN = List.of(RentalBooking.Status.REQUESTED, RentalBooking.Status.ACCEPTED);
    private static final List<RentalBooking.Status> ACCEPTED = List.of(RentalBooking.Status.ACCEPTED);

    /** What the renter asks for. Times are minutes after midnight, Sri Lanka time. */
    public record NewBooking(LocalDate startsOn, LocalDate endsOn, int pickupMinute, int returnMinute, boolean withDriver,
                             String phone, String pickupPlace, String message) {
    }

    /** @param created false when an Idempotency-Key retry returned the booking made earlier */
    public record Requested(BookingView booking, boolean created) {
    }

    private final RentalVehicleRepository vehicles;
    private final HostRepository hosts;
    private final RentalBookingRepository bookings;
    private final BlockRepository blocks;
    private final RentalReviewRepository reviews;
    private final VehicleService vehicleService;
    private final DomainEventPublisher events;
    private final Clock clock;

    public BookingService(RentalVehicleRepository vehicles, HostRepository hosts, RentalBookingRepository bookings,
                          BlockRepository blocks, RentalReviewRepository reviews, VehicleService vehicleService,
                          DomainEventPublisher events, Clock clock) {
        this.vehicles = vehicles;
        this.hosts = hosts;
        this.bookings = bookings;
        this.blocks = blocks;
        this.reviews = reviews;
        this.vehicleService = vehicleService;
        this.events = events;
        this.clock = clock;
    }

    /** The price of some days before asking, and whether they're free. */
    @Transactional(readOnly = true)
    public QuoteView quote(UUID vehicleId, LocalDate from, LocalDate to, boolean withDriver) {
        RentalVehicle vehicle = visible(vehicleId);
        vehicle.checkRequest(from, to, withDriver, today());
        return QuoteView.of(from, to, withDriver, vehicle.quote(from, to, withDriver), vehicle.getKmPerDay());
    }

    @Transactional
    public Requested request(AuthenticatedUser renter, UUID vehicleId, NewBooking request, String idempotencyKey) {
        if (idempotencyKey == null || !KEY.matcher(idempotencyKey).matches()) {
            throw new BadRequestException("IDEMPOTENCY_KEY_REQUIRED",
                    "Send an Idempotency-Key header (8 to 100 letters, digits, - or _) with each request");
        }
        var earlier = bookings.findByRenterIdAndIdempotencyKey(renter.id(), idempotencyKey);
        if (earlier.isPresent()) {
            return new Requested(view(earlier.get(), renter.id()), false);
        }
        RentalVehicle vehicle = visible(vehicleId);
        if (vehicle.isOwnedBy(renter.id())) {
            throw new BusinessRuleException("OWN_VEHICLE", "You can't rent your own vehicle");
        }
        if (!renter.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to rent a vehicle");
        }
        if (request.phone() == null || !PHONE.matcher(request.phone().strip()).matches()) {
            throw new BadRequestException("INVALID_PHONE", "Enter a phone number the owner can call");
        }
        vehicle.checkRequest(request.startsOn(), request.endsOn(), request.withDriver(), today());
        if (!bookings.findOverlapping(vehicle.getId(), ACCEPTED, request.startsOn(), request.endsOn()).isEmpty()
                || !blocks.findOverlapping(vehicle.getId(), request.startsOn(), request.endsOn()).isEmpty()) {
            throw new BusinessRuleException("DATES_TAKEN", "Some of those days are taken. Choose other days.");
        }
        if (bookings.existsByVehicleIdAndRenterIdAndStatusInAndStartsOnLessThanEqualAndEndsOnGreaterThanEqual(
                vehicle.getId(), renter.id(), OPEN, request.endsOn(), request.startsOn())) {
            throw new ConflictException("BOOKING_EXISTS", "You already asked for some of these days");
        }
        RentalBooking booking = bookings.save(new RentalBooking(new RentalBooking.Request(vehicle, renter.id(),
                renter.displayName(), renter.email(), request.phone(), request.startsOn(), request.endsOn(),
                request.pickupMinute(), request.returnMinute(), request.withDriver(), request.pickupPlace(), request.message(),
                vehicle.quote(request.startsOn(), request.endsOn(), request.withDriver()), idempotencyKey)));
        events.publish(Topics.RENTAL_EVENTS, new RentalRequested(vehicle.getId(), booking.getId(), vehicle.getOwnerId(),
                vehicle.getTitle(), booking.getRenterName(), booking.getStartsOn(), booking.getEndsOn(), booking.isWithDriver(),
                booking.getTotal()));
        return new Requested(view(booking, renter.id()), true);
    }

    /** The renter's bookings, newest first. */
    @Transactional(readOnly = true)
    public List<BookingView> mine(AuthenticatedUser renter) {
        return views(bookings.findByRenterIdOrderByStartsOnDesc(renter.id(), Limit.of(100)), renter.id());
    }

    /** One booking, for its renter or the vehicle's owner. */
    @Transactional(readOnly = true)
    public BookingView get(AuthenticatedUser user, UUID bookingId) {
        return view(involving(user, bookingId), user.id());
    }

    @Transactional
    public BookingView cancel(AuthenticatedUser renter, UUID bookingId) {
        RentalBooking booking = bookings.findById(bookingId).filter(found -> found.getRenterId().equals(renter.id()))
                .orElseThrow(() -> new NotFoundException("Booking", bookingId));
        booking.cancel(today());
        RentalVehicle vehicle = vehicles.findById(booking.getVehicleId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new RentalCancelled(vehicle.getId(), booking.getId(), booking.getOwnerId(),
                vehicle.getTitle(), booking.getRenterName(), booking.getStartsOn(), booking.getEndsOn()));
        return view(booking, renter.id());
    }

    // ── Owners ──────────────────────────────────────────────────────────────────────────

    /**
     * The owner's bookings that haven't ended (all of them with {@code all}), across their
     * vehicles or for one.
     */
    @Transactional(readOnly = true)
    public List<BookingView> forOwner(AuthenticatedUser owner, UUID vehicleId, boolean all) {
        if (vehicleId != null) {
            vehicleService.owned(owner, vehicleId);
        }
        List<RentalBooking.Status> statuses = all ? List.of(RentalBooking.Status.values()) : OPEN;
        LocalDate from = all ? LocalDate.of(2000, 1, 1) : today();
        return views(bookings.findForOwner(owner.id(), vehicleId, statuses, from, Limit.of(500)), owner.id());
    }

    @Transactional
    public BookingView accept(AuthenticatedUser owner, UUID bookingId, String message) {
        RentalBooking found = owners(owner, bookingId);
        // The lock first: accepts for this vehicle queue up here, each seeing the ones before it.
        vehicles.lockById(found.getVehicleId());
        RentalBooking booking = bookings.findById(bookingId).orElseThrow();
        if (booking.getStartsOn().isBefore(today())) {
            throw new BusinessRuleException("BOOKING_PAST", "The pickup day has passed");
        }
        if (!bookings.findOverlapping(booking.getVehicleId(), ACCEPTED, booking.getStartsOn(), booking.getEndsOn()).isEmpty()
                || !blocks.findOverlapping(booking.getVehicleId(), booking.getStartsOn(), booking.getEndsOn()).isEmpty()) {
            throw new BusinessRuleException("DATES_TAKEN",
                    "Some of these days are already taken. Decline this request, or suggest other days in a message.");
        }
        booking.accept(message);
        RentalVehicle vehicle = vehicles.findById(booking.getVehicleId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new RentalAccepted(vehicle.getId(), booking.getId(), booking.getRenterId(),
                vehicle.getTitle(), vehicle.getSlug(), booking.getStartsOn(), booking.getEndsOn(), booking.getOwnerMessage(),
                booking.getDeposit()));
        return view(booking, owner.id());
    }

    @Transactional
    public BookingView decline(AuthenticatedUser owner, UUID bookingId, String message) {
        RentalBooking booking = owners(owner, bookingId);
        booking.decline(message);
        RentalVehicle vehicle = vehicles.findById(booking.getVehicleId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new RentalDeclined(vehicle.getId(), booking.getId(), booking.getRenterId(),
                vehicle.getTitle(), vehicle.getSlug(), booking.getStartsOn(), booking.getEndsOn(), booking.getOwnerMessage()));
        return view(booking, owner.id());
    }

    @Transactional
    public BookingView recordDeposit(AuthenticatedUser owner, UUID bookingId, BigDecimal amount, String reference,
                                     LocalDate paidOn) {
        RentalBooking booking = owners(owner, bookingId);
        booking.recordDeposit(amount, reference, paidOn, today());
        RentalVehicle vehicle = vehicles.findById(booking.getVehicleId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new DepositRecorded(vehicle.getId(), booking.getId(), booking.getRenterId(),
                vehicle.getTitle(), booking.getDepositPaid(), booking.getDepositPaidOn()));
        return view(booking, owner.id());
    }

    /** The vehicle is back: the renter is asked to review it. */
    @Transactional
    public BookingView complete(AuthenticatedUser owner, UUID bookingId) {
        RentalBooking booking = owners(owner, bookingId);
        booking.complete(today(), clock.instant());
        RentalVehicle vehicle = vehicles.findById(booking.getVehicleId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new RentalCompleted(vehicle.getId(), booking.getId(), booking.getRenterId(),
                vehicle.getTitle(), vehicle.getSlug()));
        return view(booking, owner.id());
    }

    // ── Helpers ─────────────────────────────────────────────────────────────────────────

    private RentalVehicle visible(UUID vehicleId) {
        return vehicles.findById(vehicleId).filter(RentalVehicle::isVisible)
                .orElseThrow(() -> new NotFoundException("Vehicle", vehicleId));
    }

    private RentalBooking owners(AuthenticatedUser owner, UUID bookingId) {
        return bookings.findById(bookingId).filter(found -> found.getOwnerId().equals(owner.id()))
                .orElseThrow(() -> new NotFoundException("Booking", bookingId));
    }

    private RentalBooking involving(AuthenticatedUser user, UUID bookingId) {
        return bookings.findById(bookingId).filter(found -> found.involves(user.id()))
                .orElseThrow(() -> new NotFoundException("Booking", bookingId));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(RentalVehicle.ZONE));
    }

    private List<BookingView> views(List<RentalBooking> list, UUID viewerId) {
        Map<UUID, RentalVehicle> vehicleById = new HashMap<>();
        Map<UUID, Host> hostById = new HashMap<>();
        return list.stream().map(booking -> view(booking, viewerId,
                vehicleById.computeIfAbsent(booking.getVehicleId(), id -> vehicles.findById(id).orElseThrow()),
                hostById)).toList();
    }

    private BookingView view(RentalBooking booking, UUID viewerId) {
        return view(booking, viewerId, vehicles.findById(booking.getVehicleId()).orElseThrow(), new HashMap<>());
    }

    private BookingView view(RentalBooking b, UUID viewerId, RentalVehicle vehicle, Map<UUID, Host> hostById) {
        Host host = hostById.computeIfAbsent(b.getHostId(), id -> hosts.findById(id).orElseThrow());
        boolean renter = b.getRenterId().equals(viewerId);
        UUID reviewId = reviews.findByBookingId(b.getId()).map(review -> review.getId()).orElse(null);
        return new BookingView(b.getId(), vehicle.getId(), vehicle.getTitle(), vehicle.getSlug(), VehicleService.cover(vehicle),
                host.getName(), host.getPhone(), b.getOwnerId(), b.getRenterId(), b.getRenterName(), b.getRenterPhone(),
                b.getRenterEmail(), b.getStartsOn(), b.getEndsOn(), RentalViews.clock(b.getPickupMinute()),
                RentalViews.clock(b.getReturnMinute()), b.isWithDriver(), b.getPickupPlace(), b.getMessage(), b.getDays(),
                b.getVehicleAmount(), b.getDriverAmount(), b.getTotal(), b.getDeposit(), b.getStatus(), b.getOwnerMessage(),
                b.getDepositPaid(), b.getDepositReference(), b.getDepositPaidOn(),
                renter && reviewId == null && b.isReviewableOn(today()), reviewId, b.getCreatedAt());
    }
}
