package com.marketwave.station.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.station.application.StationViews.BookingView;
import com.marketwave.station.application.StationViews.SlotView;
import com.marketwave.station.domain.Booking;
import com.marketwave.station.domain.BookingRepository;
import com.marketwave.station.domain.ServiceItem;
import com.marketwave.station.domain.Station;
import com.marketwave.station.domain.StationRepository;
import com.marketwave.station.domain.event.BookingAccepted;
import com.marketwave.station.domain.event.BookingCancelled;
import com.marketwave.station.domain.event.BookingDeclined;
import com.marketwave.station.domain.event.BookingRequested;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Booking a time at a station. Customers ask for one of the station's slots; the owner accepts
 * or declines. Accepting takes the station's row lock and counts the accepted bookings at that
 * time against the bays, so two owners' tabs (or a race with another accept) can never put more
 * cars in a slot than the station has bays.
 */
@Service
public class BookingService {

    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9_-]{8,100}$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9 ()-]{7,30}$");
    private static final List<Booking.Status> OPEN = List.of(Booking.Status.REQUESTED, Booking.Status.ACCEPTED);

    public record NewBooking(String serviceKey, Instant startsAt, String phone, String note) {
    }

    /** @param created false when an Idempotency-Key retry returned the booking made earlier */
    public record Requested(BookingView booking, boolean created) {
    }

    private final StationRepository stations;
    private final BookingRepository bookings;
    private final StationService stationService;
    private final DomainEventPublisher events;
    private final Clock clock;

    public BookingService(StationRepository stations, BookingRepository bookings, StationService stationService,
                          DomainEventPublisher events, Clock clock) {
        this.stations = stations;
        this.bookings = bookings;
        this.stationService = stationService;
        this.events = events;
        this.clock = clock;
    }

    /** A day's booking times, each with whether a bay is still free. */
    @Transactional(readOnly = true)
    public List<SlotView> slots(UUID stationId, LocalDate date) {
        Station station = visible(stationId);
        if (!station.isBookingsOpen()) {
            return List.of();
        }
        List<Instant> times = station.slotsOn(date, clock.instant());
        if (times.isEmpty()) {
            return List.of();
        }
        Map<Instant, Long> accepted = accepted(station.getId(), times.getFirst(), times.getLast().plusSeconds(1));
        return times.stream().map(time -> new SlotView(time, accepted.getOrDefault(time, 0L) < station.getBays())).toList();
    }

    @Transactional
    public Requested request(AuthenticatedUser customer, UUID stationId, NewBooking request, String idempotencyKey) {
        if (idempotencyKey == null || !KEY.matcher(idempotencyKey).matches()) {
            throw new BadRequestException("IDEMPOTENCY_KEY_REQUIRED",
                    "Send an Idempotency-Key header (8 to 100 letters, digits, - or _) with each booking");
        }
        var earlier = bookings.findByCustomerIdAndIdempotencyKey(customer.id(), idempotencyKey);
        if (earlier.isPresent()) {
            return new Requested(BookingView.of(earlier.get(), visible(earlier.get().getStationId())), false);
        }
        Station station = visible(stationId);
        Instant now = clock.instant();
        if (station.isOwnedBy(customer.id())) {
            throw new BusinessRuleException("OWN_STATION", "You can't book your own station");
        }
        if (!customer.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Confirm your email address to book a time");
        }
        if (request.phone() == null || !PHONE.matcher(request.phone().strip()).matches()) {
            throw new BadRequestException("INVALID_PHONE", "Enter a phone number the station can call");
        }
        if (request.note() != null && request.note().strip().length() > 500) {
            throw new BadRequestException("NOTE_TOO_LONG", "Keep the note to 500 characters");
        }
        ServiceItem service = request.serviceKey() == null || request.serviceKey().isBlank() ? null
                : station.service(request.serviceKey())
                        .orElseThrow(() -> new BadRequestException("UNKNOWN_SERVICE", "Choose one of the station's services"));
        if (request.startsAt() == null || !station.takesBookingAt(request.startsAt(), now)) {
            throw new BusinessRuleException("NOT_A_SLOT", "Choose one of the station's free times");
        }
        if (bookings.countByStationIdAndStartsAtAndStatus(station.getId(), request.startsAt(), Booking.Status.ACCEPTED)
                >= station.getBays()) {
            throw new BusinessRuleException("SLOT_FULL", "That time is fully booked. Choose another.");
        }
        if (bookings.existsByStationIdAndCustomerIdAndStartsAtAndStatusIn(station.getId(), customer.id(),
                request.startsAt(), OPEN)) {
            throw new ConflictException("BOOKING_EXISTS", "You already asked for this time");
        }
        Booking booking = bookings.save(new Booking(new Booking.Request(station.getId(), customer.id(),
                customer.displayName(), customer.email(), request.phone(), service, request.startsAt(), request.note(),
                idempotencyKey)));
        events.publish(Topics.STATION_EVENTS, new BookingRequested(station.getId(), booking.getId(), station.getOwnerId(),
                station.getName(), booking.getCustomerName(), booking.getServiceName(), booking.getStartsAt()));
        return new Requested(BookingView.of(booking, station), true);
    }

    @Transactional(readOnly = true)
    public List<BookingView> mine(AuthenticatedUser customer) {
        Map<UUID, Station> seen = new HashMap<>();
        return bookings.findByCustomerIdOrderByStartsAtDesc(customer.id(), Limit.of(100)).stream()
                .map(booking -> BookingView.of(booking, seen.computeIfAbsent(booking.getStationId(),
                        id -> stations.findById(id).orElseThrow())))
                .toList();
    }

    @Transactional
    public BookingView cancel(AuthenticatedUser customer, UUID bookingId) {
        Booking booking = bookings.findById(bookingId).filter(found -> found.getCustomerId().equals(customer.id()))
                .orElseThrow(() -> new NotFoundException("Booking", bookingId));
        booking.cancel(clock.instant());
        Station station = stations.findById(booking.getStationId()).orElseThrow();
        events.publish(Topics.STATION_EVENTS, new BookingCancelled(station.getId(), booking.getId(), station.getOwnerId(),
                station.getName(), booking.getCustomerName(), booking.getStartsAt()));
        return BookingView.of(booking, station);
    }

    // ── Owners ──────────────────────────────────────────────────────────────────────────

    /** The station's bookings from today on: waiting requests and accepted ones (and closed ones when asked). */
    @Transactional(readOnly = true)
    public List<BookingView> forStation(AuthenticatedUser owner, UUID stationId, boolean includeClosed) {
        Station station = stationService.owned(owner, stationId);
        Instant from = LocalDate.now(clock.withZone(Station.ZONE)).atStartOfDay(Station.ZONE).toInstant();
        List<Booking.Status> statuses = includeClosed ? List.of(Booking.Status.values()) : OPEN;
        return bookings.findForStation(station.getId(), statuses, from, Limit.of(500)).stream()
                .map(booking -> BookingView.of(booking, station)).toList();
    }

    @Transactional
    public BookingView accept(AuthenticatedUser owner, UUID stationId, UUID bookingId, String message) {
        // The lock first: accepts for this station queue up here, each counting the ones before it.
        stations.lockById(stationId);
        Station station = stationService.owned(owner, stationId);
        Booking booking = bookings.findByIdAndStationId(bookingId, station.getId())
                .orElseThrow(() -> new NotFoundException("Booking", bookingId));
        if (!booking.getStartsAt().isAfter(clock.instant())) {
            throw new BusinessRuleException("BOOKING_PAST", "This time has already passed");
        }
        if (bookings.countByStationIdAndStartsAtAndStatus(station.getId(), booking.getStartsAt(), Booking.Status.ACCEPTED)
                >= station.getBays()) {
            throw new BusinessRuleException("SLOT_FULL",
                    "Every bay is booked at that time. Decline this request, or suggest another time in a message.");
        }
        booking.accept(message);
        events.publish(Topics.STATION_EVENTS, new BookingAccepted(station.getId(), booking.getId(), booking.getCustomerId(),
                station.getName(), station.getSlug(), booking.getServiceName(), booking.getStartsAt(), booking.getOwnerMessage()));
        return BookingView.of(booking, station);
    }

    @Transactional
    public BookingView decline(AuthenticatedUser owner, UUID stationId, UUID bookingId, String message) {
        Station station = stationService.owned(owner, stationId);
        Booking booking = bookings.findByIdAndStationId(bookingId, station.getId())
                .orElseThrow(() -> new NotFoundException("Booking", bookingId));
        booking.decline(message);
        events.publish(Topics.STATION_EVENTS, new BookingDeclined(station.getId(), booking.getId(), booking.getCustomerId(),
                station.getName(), station.getSlug(), booking.getServiceName(), booking.getStartsAt(), booking.getOwnerMessage()));
        return BookingView.of(booking, station);
    }

    private Station visible(UUID stationId) {
        return stations.findById(stationId).filter(Station::isVisible)
                .orElseThrow(() -> new NotFoundException("Station", stationId));
    }

    private Map<Instant, Long> accepted(UUID stationId, Instant from, Instant to) {
        Map<Instant, Long> counts = new HashMap<>();
        for (Object[] row : bookings.countAcceptedBetween(stationId, from, to)) {
            counts.put((Instant) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }
}
