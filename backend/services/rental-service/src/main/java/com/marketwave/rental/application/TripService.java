package com.marketwave.rental.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.TripViews.RequestDetail;
import com.marketwave.rental.application.TripViews.RequestView;
import com.marketwave.rental.application.TripViews.TripDetail;
import com.marketwave.rental.application.TripViews.TripSummary;
import com.marketwave.rental.application.TripViews.TripView;
import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostRepository;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.Trip;
import com.marketwave.rental.domain.TripBus;
import com.marketwave.rental.domain.TripBusRepository;
import com.marketwave.rental.domain.TripRepository;
import com.marketwave.rental.domain.TripRequest;
import com.marketwave.rental.domain.TripRequestRepository;
import com.marketwave.rental.domain.TripReviewRepository;
import com.marketwave.rental.domain.event.TripCompleted;
import com.marketwave.rental.domain.event.TripConfirmed;
import com.marketwave.rental.domain.event.TripDeclined;
import com.marketwave.rental.domain.event.TripQuoted;
import com.marketwave.rental.domain.event.TripRequested;
import com.marketwave.rental.domain.event.TripWithdrawn;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Trips: a traveller plans one (private to them), asks buses that are free on its days and big
 * enough for the group, and confirms one operator's quote. Confirming locks the trip's row and
 * then the bus's, and refuses days the bus is already confirmed for, so a bus never takes two
 * trips on one day and a trip never gets two buses. The trip's other requests are withdrawn.
 */
@Service
public class TripService {

    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9_-]{8,100}$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9 ()-]{7,30}$");
    private static final List<TripRequest.Status> OPEN = List.of(TripRequest.Status.REQUESTED, TripRequest.Status.QUOTED);
    private static final List<TripRequest.Status> CURRENT = List.of(TripRequest.Status.REQUESTED, TripRequest.Status.QUOTED,
            TripRequest.Status.CONFIRMED);
    /** Buses a trip may be waiting on at once. */
    static final int MAX_OPEN = 10;

    /** What the traveller sends a bus with their trip. */
    public record NewRequest(String phone, String message) {
    }

    /** @param created false when an Idempotency-Key retry returned the request made earlier */
    public record Asked(RequestView request, boolean created) {
    }

    private final TripRepository trips;
    private final TripRequestRepository requests;
    private final TripBusRepository buses;
    private final HostRepository hosts;
    private final TripReviewRepository reviews;
    private final DomainEventPublisher events;
    private final Clock clock;

    public TripService(TripRepository trips, TripRequestRepository requests, TripBusRepository buses, HostRepository hosts,
                       TripReviewRepository reviews, DomainEventPublisher events, Clock clock) {
        this.trips = trips;
        this.requests = requests;
        this.buses = buses;
        this.hosts = hosts;
        this.reviews = reviews;
        this.events = events;
        this.clock = clock;
    }

    // ── The traveller's trips ───────────────────────────────────────────────────────────

    @Transactional
    public TripView create(AuthenticatedUser traveller, Trip.Plan plan) {
        return TripView.of(trips.save(new Trip(traveller.id(), traveller.displayName(), plan, today())));
    }

    /** The traveller's trips, the latest first, each with where its bus stands. */
    @Transactional(readOnly = true)
    public List<TripSummary> mine(AuthenticatedUser traveller) {
        List<Trip> list = trips.findByTravellerIdOrderByStartsOnDesc(traveller.id(), Limit.of(100));
        Map<UUID, List<TripRequest>> byTrip = list.isEmpty() ? Map.of()
                : requests.findByTripIdIn(list.stream().map(Trip::getId).toList()).stream()
                        .collect(Collectors.groupingBy(TripRequest::getTripId));
        Map<UUID, TripBus> busById = new HashMap<>();
        return list.stream().map(trip -> {
            List<TripRequest> asked = byTrip.getOrDefault(trip.getId(), List.of());
            TripRequest booked = asked.stream().filter(request -> request.getStatus() == TripRequest.Status.CONFIRMED
                    || request.getStatus() == TripRequest.Status.COMPLETED).findFirst().orElse(null);
            long quotes = asked.stream().filter(request -> request.getStatus() == TripRequest.Status.QUOTED).count();
            String busStatus = booked != null ? booked.getStatus().name()
                    : quotes > 0 ? "QUOTED"
                    : asked.stream().anyMatch(request -> request.getStatus() == TripRequest.Status.REQUESTED) ? "ASKED" : "NONE";
            String busName = booked == null ? null : bus(booked.getBusId(), busById).getName();
            return new TripSummary(trip.getId(), trip.getTitle(), trip.getPurpose(), trip.getGroupSize(), trip.getStartsOn(),
                    trip.getEndsOn(), trip.getDistanceKm(), trip.isCancelled(), busStatus, busName, quotes);
        }).toList();
    }

    /** One of the traveller's trips with every bus they asked. */
    @Transactional(readOnly = true)
    public TripDetail get(AuthenticatedUser traveller, UUID tripId) {
        Trip trip = own(traveller, tripId);
        return new TripDetail(TripView.of(trip), views(requests.findByTripIdOrderByCreatedAtAsc(tripId), traveller.id()));
    }

    /**
     * The traveller's change, from the version they started with. New days or a new group size
     * withdraw the requests still waiting: the buses were asked about other days or fewer people.
     */
    @Transactional
    public TripView update(AuthenticatedUser traveller, UUID tripId, long version, Trip.Plan plan) {
        Trip trip = own(traveller, tripId);
        if (trip.getVersion() != version) {
            throw new ConflictException("TRIP_CHANGED", "This trip changed since you opened it. Reload and try again.");
        }
        LocalDate startsOn = trip.getStartsOn();
        LocalDate endsOn = trip.getEndsOn();
        int groupSize = trip.getGroupSize();
        trip.update(plan, today(), requests.existsByTripIdAndStatus(tripId, TripRequest.Status.CONFIRMED));
        if (!trip.getStartsOn().equals(startsOn) || !trip.getEndsOn().equals(endsOn) || trip.getGroupSize() != groupSize) {
            withdrawOpen(trip, null);
        }
        trips.flush();
        return TripView.of(trip);
    }

    /** Calls the trip off: every bus asked or confirmed hears about it. */
    @Transactional
    public TripView cancel(AuthenticatedUser traveller, UUID tripId) {
        Trip trip = own(traveller, tripId);
        if (trip.isCancelled()) {
            return TripView.of(trip);
        }
        for (TripRequest request : requests.findByTripIdOrderByCreatedAtAsc(tripId)) {
            if (request.getStatus() == TripRequest.Status.CONFIRMED || request.isOpen()) {
                withdraw(request, trip);
            }
        }
        trip.cancel();
        return TripView.of(trip);
    }

    // ── Asking buses ────────────────────────────────────────────────────────────────────

    @Transactional
    public Asked ask(AuthenticatedUser traveller, UUID tripId, UUID busId, NewRequest form, String idempotencyKey) {
        if (idempotencyKey == null || !KEY.matcher(idempotencyKey).matches()) {
            throw new BadRequestException("IDEMPOTENCY_KEY_REQUIRED",
                    "Send an Idempotency-Key header (8 to 100 letters, digits, - or _) with each request");
        }
        var earlier = requests.findByTravellerIdAndIdempotencyKey(traveller.id(), idempotencyKey);
        if (earlier.isPresent()) {
            return new Asked(view(earlier.get(), traveller.id()), false);
        }
        Trip trip = open(own(traveller, tripId));
        TripBus bus = buses.findById(busId).filter(TripBus::isVisible).orElseThrow(() -> new NotFoundException("Bus", busId));
        if (bus.isOwnedBy(traveller.id())) {
            throw new BusinessRuleException("OWN_BUS", "You can't hire your own bus");
        }
        if (!traveller.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to hire a bus");
        }
        if (form.phone() == null || !PHONE.matcher(form.phone().strip()).matches()) {
            throw new BadRequestException("INVALID_PHONE", "Enter a phone number the operator can call");
        }
        if (bus.getSeats() < trip.getGroupSize()) {
            throw new BusinessRuleException("TOO_FEW_SEATS",
                    "This bus seats " + bus.getSeats() + ", and your group is " + trip.getGroupSize());
        }
        if (requests.existsByTripIdAndStatus(tripId, TripRequest.Status.CONFIRMED)) {
            throw new BusinessRuleException("TRIP_BOOKED", "A bus is already confirmed for this trip");
        }
        if (!requests.findConfirmedOverlapping(bus.getId(), trip.getStartsOn(), trip.getEndsOn()).isEmpty()) {
            throw new BusinessRuleException("DATES_TAKEN", "This bus is booked on some of your trip's days");
        }
        List<TripRequest> asked = requests.findByTripIdOrderByCreatedAtAsc(tripId);
        if (asked.stream().anyMatch(request -> request.getBusId().equals(bus.getId()) && request.isOpen())) {
            throw new ConflictException("REQUEST_EXISTS", "You already asked this bus about this trip");
        }
        if (asked.stream().filter(TripRequest::isOpen).count() >= MAX_OPEN) {
            throw new BusinessRuleException("TOO_MANY_REQUESTS",
                    "You're waiting on " + MAX_OPEN + " buses for this trip. Withdraw one to ask another.");
        }
        TripRequest request = requests.save(new TripRequest(trip, bus, form.phone(), form.message(), idempotencyKey));
        events.publish(Topics.RENTAL_EVENTS, new TripRequested(bus.getId(), request.getId(), bus.getOwnerId(), bus.getName(),
                trip.getTravellerName(), trip.getTitle(), trip.getStartsOn(), trip.getEndsOn(), trip.getGroupSize(),
                trip.getDistanceKm()));
        return new Asked(view(request, traveller.id()), true);
    }

    /**
     * The traveller takes a quote. The trip's row is locked first (two quotes for one trip are
     * confirmed one after the other), then the bus's (two trips for one bus likewise).
     */
    @Transactional
    public RequestView confirm(AuthenticatedUser traveller, UUID requestId) {
        TripRequest found = travellers(traveller, requestId);
        trips.lockById(found.getTripId());
        buses.lockById(found.getBusId());
        TripRequest request = requests.findById(requestId).orElseThrow();
        Trip trip = open(trips.findById(request.getTripId()).orElseThrow());
        if (request.getStatus() != TripRequest.Status.QUOTED) {
            throw new BusinessRuleException("REQUEST_CLOSED", "Only a quoted request can be confirmed");
        }
        if (requests.existsByTripIdAndStatus(trip.getId(), TripRequest.Status.CONFIRMED)) {
            throw new BusinessRuleException("TRIP_BOOKED", "A bus is already confirmed for this trip");
        }
        if (!requests.findConfirmedOverlapping(request.getBusId(), request.getStartsOn(), request.getEndsOn()).isEmpty()) {
            throw new BusinessRuleException("DATES_TAKEN",
                    "This bus was booked for some of your days in the meantime. Confirm another quote.");
        }
        request.confirm(clock.instant());
        withdrawOpen(trip, request.getId());
        TripBus bus = buses.findById(request.getBusId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new TripConfirmed(bus.getId(), request.getId(), request.getOwnerId(), bus.getName(),
                trip.getTitle(), trip.getTravellerName(), request.getStartsOn(), request.getEndsOn(), request.getQuoteAmount()));
        return view(request, traveller.id());
    }

    /** The traveller no longer wants this bus (before the trip starts, once it's confirmed). */
    @Transactional
    public RequestView withdraw(AuthenticatedUser traveller, UUID requestId) {
        TripRequest request = travellers(traveller, requestId);
        withdraw(request, trips.findById(request.getTripId()).orElseThrow());
        return view(request, traveller.id());
    }

    // ── Operators ───────────────────────────────────────────────────────────────────────

    /** The operator's requests that haven't ended (all of them with {@code all}), soonest first. */
    @Transactional(readOnly = true)
    public List<RequestView> inbox(AuthenticatedUser owner, boolean all) {
        List<TripRequest.Status> statuses = all ? List.of(TripRequest.Status.values()) : CURRENT;
        LocalDate from = all ? LocalDate.of(2000, 1, 1) : today();
        return views(requests.findForOwner(owner.id(), statuses, from, Limit.of(500)), owner.id());
    }

    /** A request with its trip's schedule, for the traveller or the bus's operator. */
    @Transactional(readOnly = true)
    public RequestDetail detail(AuthenticatedUser user, UUID requestId) {
        TripRequest request = requests.findById(requestId).filter(found -> found.involves(user.id()))
                .orElseThrow(() -> new NotFoundException("Request", requestId));
        return new RequestDetail(view(request, user.id()), TripView.of(trips.findById(request.getTripId()).orElseThrow()));
    }

    /** The operator's price for the whole trip; they can change it until the traveller confirms. */
    @Transactional
    public RequestView quote(AuthenticatedUser owner, UUID requestId, BigDecimal amount, String note, String reply) {
        TripRequest request = owners(owner, requestId);
        Trip trip = open(trips.findById(request.getTripId()).orElseThrow());
        request.quote(amount, note, reply, clock.instant());
        TripBus bus = buses.findById(request.getBusId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new TripQuoted(bus.getId(), request.getId(), request.getTravellerId(), trip.getId(),
                bus.getName(), trip.getTitle(), request.getQuoteAmount(), request.getOwnerMessage()));
        return view(request, owner.id());
    }

    @Transactional
    public RequestView decline(AuthenticatedUser owner, UUID requestId, String reply) {
        TripRequest request = owners(owner, requestId);
        request.decline(reply);
        Trip trip = trips.findById(request.getTripId()).orElseThrow();
        TripBus bus = buses.findById(request.getBusId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new TripDeclined(bus.getId(), request.getId(), request.getTravellerId(), trip.getId(),
                bus.getName(), trip.getTitle(), request.getOwnerMessage()));
        return view(request, owner.id());
    }

    /** The trip is done: the traveller is asked to review the bus and its crew. */
    @Transactional
    public RequestView complete(AuthenticatedUser owner, UUID requestId) {
        TripRequest request = owners(owner, requestId);
        request.complete(today());
        TripBus bus = buses.findById(request.getBusId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new TripCompleted(bus.getId(), request.getId(), request.getTravellerId(),
                request.getTripId(), bus.getName()));
        return view(request, owner.id());
    }

    // ── Helpers ─────────────────────────────────────────────────────────────────────────

    private void withdraw(TripRequest request, Trip trip) {
        boolean wasConfirmed = request.getStatus() == TripRequest.Status.CONFIRMED;
        request.withdraw(today());
        TripBus bus = buses.findById(request.getBusId()).orElseThrow();
        events.publish(Topics.RENTAL_EVENTS, new TripWithdrawn(bus.getId(), request.getId(), request.getOwnerId(), bus.getName(),
                trip.getTitle(), trip.getTravellerName(), wasConfirmed));
    }

    /** Withdraws the trip's requests still waiting, except {@code keep}. */
    private void withdrawOpen(Trip trip, UUID keep) {
        requests.findByTripIdOrderByCreatedAtAsc(trip.getId()).stream()
                .filter(request -> request.isOpen() && !request.getId().equals(keep))
                .forEach(request -> withdraw(request, trip));
    }

    private Trip own(AuthenticatedUser traveller, UUID tripId) {
        return trips.findById(tripId).filter(trip -> trip.isOwnedBy(traveller.id()))
                .orElseThrow(() -> new NotFoundException("Trip", tripId));
    }

    /** A trip that can still take a bus: not cancelled and not started. */
    private Trip open(Trip trip) {
        if (trip.isCancelled()) {
            throw new BusinessRuleException("TRIP_CANCELLED", "This trip was cancelled");
        }
        if (trip.getStartsOn().isBefore(today())) {
            throw new BusinessRuleException("TRIP_STARTED", "This trip has started");
        }
        return trip;
    }

    private TripRequest travellers(AuthenticatedUser traveller, UUID requestId) {
        return requests.findById(requestId).filter(found -> found.getTravellerId().equals(traveller.id()))
                .orElseThrow(() -> new NotFoundException("Request", requestId));
    }

    private TripRequest owners(AuthenticatedUser owner, UUID requestId) {
        return requests.findById(requestId).filter(found -> found.getOwnerId().equals(owner.id()))
                .orElseThrow(() -> new NotFoundException("Request", requestId));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(RentalVehicle.ZONE));
    }

    private TripBus bus(UUID busId, Map<UUID, TripBus> busById) {
        return busById.computeIfAbsent(busId, id -> buses.findById(id).orElseThrow());
    }

    private List<RequestView> views(List<TripRequest> list, UUID viewerId) {
        Map<UUID, TripBus> busById = new HashMap<>();
        Map<UUID, Host> hostById = new HashMap<>();
        Map<UUID, Trip> tripById = new HashMap<>();
        return list.stream().map(request -> view(request, viewerId, busById, hostById, tripById)).toList();
    }

    private RequestView view(TripRequest request, UUID viewerId) {
        return view(request, viewerId, new HashMap<>(), new HashMap<>(), new HashMap<>());
    }

    private RequestView view(TripRequest r, UUID viewerId, Map<UUID, TripBus> busById, Map<UUID, Host> hostById,
                             Map<UUID, Trip> tripById) {
        TripBus bus = bus(r.getBusId(), busById);
        Host host = hostById.computeIfAbsent(r.getHostId(), id -> hosts.findById(id).orElseThrow());
        Trip trip = tripById.computeIfAbsent(r.getTripId(), id -> trips.findById(id).orElseThrow());
        int days = (int) ChronoUnit.DAYS.between(r.getStartsOn(), r.getEndsOn()) + 1;
        UUID reviewId = reviews.findByRequestId(r.getId()).map(review -> review.getId()).orElse(null);
        boolean traveller = r.getTravellerId().equals(viewerId);
        return new RequestView(r.getId(), trip.getId(), trip.getTitle(), bus.getId(), bus.getName(), bus.getSlug(),
                TripBusService.cover(bus), host.getName(), host.getPhone(), trip.getTravellerName(), r.getPhone(),
                r.getStartsOn(), r.getEndsOn(), r.getGroupSize(), r.getDistanceKm(), r.getMessage(), r.getStatus(),
                r.getQuoteAmount(), r.getQuoteNote(), r.getOwnerMessage(), bus.suggestedPrice(days, r.getDistanceKm()),
                traveller && reviewId == null && r.isReviewableOn(today()), reviewId, r.getCreatedAt());
    }
}
