package com.marketwave.rental.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.RentalViews.BlockView;
import com.marketwave.rental.application.RentalViews.BusyDays;
import com.marketwave.rental.application.RentalViews.HostView;
import com.marketwave.rental.application.RentalViews.OwnedVehicle;
import com.marketwave.rental.application.RentalViews.PendingVehicle;
import com.marketwave.rental.application.RentalViews.RatingView;
import com.marketwave.rental.application.RentalViews.VehicleCard;
import com.marketwave.rental.application.RentalViews.VehicleDetail;
import com.marketwave.rental.application.RentalViews.VehicleRef;
import com.marketwave.rental.application.RentalViews.VehicleSummary;
import com.marketwave.rental.domain.Block;
import com.marketwave.rental.domain.BlockRepository;
import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostRepository;
import com.marketwave.rental.domain.RentalBooking;
import com.marketwave.rental.domain.RentalBookingRepository;
import com.marketwave.rental.domain.RentalReviewRepository;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.RentalVehicleRepository;
import com.marketwave.rental.domain.VehicleStatus;
import com.marketwave.rental.domain.event.VehicleApproved;
import com.marketwave.rental.domain.event.VehicleRejected;
import com.marketwave.rental.domain.event.VehicleSuspended;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Vehicles: owners list and edit them; an admin approves each new one once; anyone reads the
 * approved ones and the days they're taken. Owners see their own whatever the status.
 */
@Service
public class VehicleService {

    /** The availability calendar covers at most this many days per call. */
    private static final int MAX_RANGE_DAYS = 400;

    private final RentalVehicleRepository vehicles;
    private final HostRepository hosts;
    private final BlockRepository blocks;
    private final RentalBookingRepository bookings;
    private final RentalReviewRepository reviews;
    private final DomainEventPublisher events;
    private final Clock clock;

    public VehicleService(RentalVehicleRepository vehicles, HostRepository hosts, BlockRepository blocks,
                          RentalBookingRepository bookings, RentalReviewRepository reviews, DomainEventPublisher events,
                          Clock clock) {
        this.vehicles = vehicles;
        this.hosts = hosts;
        this.blocks = blocks;
        this.bookings = bookings;
        this.reviews = reviews;
        this.events = events;
        this.clock = clock;
    }

    // ── Owners ──────────────────────────────────────────────────────────────────────────

    /** A new vehicle, sent for an admin's approval. The owner makes their profile first. */
    @Transactional
    public OwnedVehicle create(AuthenticatedUser owner, RentalVehicle.Profile profile) {
        Host host = hosts.findByUserId(owner.id()).orElseThrow(() ->
                new BusinessRuleException("PROFILE_REQUIRED", "Set up your rental profile before listing a vehicle"));
        String base = HostService.slugOf(profile.title() + " " + profile.city());
        return OwnedVehicle.of(vehicles.save(new RentalVehicle(host, base, profile, clock.instant())));
    }

    /** The owner's edit, from the version they started with. */
    @Transactional
    public OwnedVehicle update(AuthenticatedUser owner, UUID vehicleId, long version, RentalVehicle.Profile profile) {
        RentalVehicle vehicle = owned(owner, vehicleId);
        if (vehicle.getVersion() != version) {
            throw new ConflictException("VEHICLE_CHANGED", "This vehicle changed since you opened it. Reload and try again.");
        }
        vehicle.update(profile, clock.instant());
        return OwnedVehicle.of(vehicle);
    }

    @Transactional
    public OwnedVehicle resubmit(AuthenticatedUser owner, UUID vehicleId) {
        RentalVehicle vehicle = owned(owner, vehicleId);
        vehicle.resubmit(clock.instant());
        return OwnedVehicle.of(vehicle);
    }

    @Transactional
    public OwnedVehicle pause(AuthenticatedUser owner, UUID vehicleId, boolean paused) {
        RentalVehicle vehicle = owned(owner, vehicleId);
        if (paused) {
            vehicle.pause();
        } else {
            vehicle.resume();
        }
        return OwnedVehicle.of(vehicle);
    }

    @Transactional(readOnly = true)
    public List<VehicleSummary> mine(AuthenticatedUser owner) {
        Map<UUID, Long> waiting = new HashMap<>();
        for (Object[] row : bookings.countWaitingByVehicle(owner.id())) {
            waiting.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        return vehicles.findByOwnerIdOrderByCreatedAtDesc(owner.id()).stream()
                .map(vehicle -> new VehicleSummary(vehicle.getId(), vehicle.getSlug(), vehicle.getTitle(), vehicle.getCategory(),
                        cover(vehicle), vehicle.getDailyRate(), vehicle.getStatus(), vehicle.getStatusReason(),
                        vehicle.getRatingAverage(), vehicle.getRatingCount(), waiting.getOrDefault(vehicle.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public OwnedVehicle manage(AuthenticatedUser owner, UUID vehicleId) {
        return OwnedVehicle.of(owned(owner, vehicleId));
    }

    @Transactional(readOnly = true)
    public List<BlockView> blocks(AuthenticatedUser owner, UUID vehicleId) {
        RentalVehicle vehicle = owned(owner, vehicleId);
        return blocks.findByVehicleIdAndEndsOnGreaterThanEqualOrderByStartsOn(vehicle.getId(), today()).stream()
                .map(BlockView::of).toList();
    }

    /** The owner keeps some days back. Days already promised to a renter can't be blocked. */
    @Transactional
    public BlockView block(AuthenticatedUser owner, UUID vehicleId, LocalDate from, LocalDate to, String note) {
        vehicles.lockById(vehicleId);
        RentalVehicle vehicle = owned(owner, vehicleId);
        Block block = new Block(vehicle.getId(), from, to, note, today());
        if (!bookings.findOverlapping(vehicle.getId(), List.of(RentalBooking.Status.ACCEPTED), from, to).isEmpty()) {
            throw new BusinessRuleException("DATES_TAKEN", "A renter has some of these days. Cancel with them first.");
        }
        return BlockView.of(blocks.save(block));
    }

    @Transactional
    public void unblock(AuthenticatedUser owner, UUID vehicleId, UUID blockId) {
        RentalVehicle vehicle = owned(owner, vehicleId);
        blocks.delete(blocks.findByIdAndVehicleId(blockId, vehicle.getId())
                .orElseThrow(() -> new NotFoundException("Blocked days", blockId)));
    }

    /** The owner's vehicle, or a 404 for anyone else's (a 403 would confirm it exists). */
    RentalVehicle owned(AuthenticatedUser user, UUID vehicleId) {
        RentalVehicle vehicle = vehicles.findById(vehicleId).orElseThrow(() -> new NotFoundException("Vehicle", vehicleId));
        if (!vehicle.isOwnedBy(user.id())) {
            throw new NotFoundException("Vehicle", vehicleId);
        }
        return vehicle;
    }

    // ── Everyone ────────────────────────────────────────────────────────────────────────

    /** A vehicle's public page. Not approved: only its owner (and staff) may look, to preview it. */
    @Transactional(readOnly = true)
    public VehicleDetail detail(String slug, AuthenticatedUser viewer) {
        RentalVehicle v = vehicles.findBySlug(slug).orElseThrow(() -> new NotFoundException("Vehicle", slug));
        boolean mayPreview = viewer != null && (v.isOwnedBy(viewer.id()) || viewer.isStaff());
        if (!v.isVisible() && !mayPreview) {
            throw new NotFoundException("Vehicle", slug);
        }
        Host host = hosts.findById(v.getHostId()).orElseThrow();
        return new VehicleDetail(v.getId(), v.getSlug(), v.getTitle(), v.getCategory(), v.getMake(), v.getModel(), v.getYear(),
                v.getTransmission(), v.getFuel(), v.getSeats(), v.getLuggage(), v.isAirConditioned(), v.getFeatures(),
                v.getPhotos(), v.getDescription(), v.getCity(), v.getLatitude(), v.getLongitude(), v.getDailyRate(),
                v.getWeeklyRate(), v.getKmPerDay(), v.getExtraKmRate(), v.getDeposit(), v.getDriverOption(),
                v.getDriverDailyRate(), v.getMinAge(), v.getLicenceYears(), v.getRules(), v.getMinDays(), v.getMaxDays(),
                v.getStatus(), rating(v), HostView.of(host), v.getOwnerId());
    }

    /** What chat-service needs to name a vehicle in a conversation. */
    @Transactional(readOnly = true)
    public VehicleRef ref(UUID vehicleId) {
        RentalVehicle vehicle = vehicles.findById(vehicleId).orElseThrow(() -> new NotFoundException("Vehicle", vehicleId));
        Host host = hosts.findById(vehicle.getHostId()).orElseThrow();
        return new VehicleRef(vehicle.getId(), vehicle.getOwnerId(), vehicle.getTitle(), vehicle.getSlug(), cover(vehicle),
                vehicle.getDailyRate(), host.getName(), vehicle.isVisible());
    }

    /**
     * The days a vehicle is taken between two days (accepted bookings and the owner's blocks),
     * without saying who has them. Overlapping or touching ranges are merged.
     */
    @Transactional(readOnly = true)
    public List<BusyDays> busy(UUID vehicleId, LocalDate from, LocalDate to) {
        RentalVehicle vehicle = vehicles.findById(vehicleId).filter(RentalVehicle::isVisible)
                .orElseThrow(() -> new NotFoundException("Vehicle", vehicleId));
        if (from == null || to == null || to.isBefore(from) || from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw new BadRequestException("INVALID_RANGE", "Ask for up to " + MAX_RANGE_DAYS + " days at a time");
        }
        List<BusyDays> ranges = new ArrayList<>();
        bookings.findOverlapping(vehicle.getId(), List.of(RentalBooking.Status.ACCEPTED), from, to)
                .forEach(booking -> ranges.add(new BusyDays(booking.getStartsOn(), booking.getEndsOn(), "BOOKED")));
        blocks.findOverlapping(vehicle.getId(), from, to)
                .forEach(block -> ranges.add(new BusyDays(block.getStartsOn(), block.getEndsOn(), "BLOCKED")));
        ranges.sort(Comparator.comparing(BusyDays::from));
        List<BusyDays> merged = new ArrayList<>();
        for (BusyDays range : ranges) {
            BusyDays last = merged.isEmpty() ? null : merged.getLast();
            if (last != null && !range.from().isAfter(last.to().plusDays(1))) {
                merged.set(merged.size() - 1, new BusyDays(last.from(),
                        range.to().isAfter(last.to()) ? range.to() : last.to(), "TAKEN"));
            } else {
                merged.add(new BusyDays(range.from(), range.to(), "TAKEN"));
            }
        }
        return merged;
    }

    // ── Staff ───────────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<PendingVehicle> pending() {
        return vehicles.findByStatusOrderBySubmittedAtAsc(VehicleStatus.PENDING, Limit.of(100)).stream()
                .map(vehicle -> {
                    Host host = hosts.findById(vehicle.getHostId()).orElseThrow();
                    return new PendingVehicle(vehicle.getId(), vehicle.getSlug(), vehicle.getTitle(), vehicle.getCategory(),
                            vehicle.getMake(), vehicle.getModel(), vehicle.getYear(), vehicle.getCity(), cover(vehicle),
                            vehicle.getDailyRate(), vehicle.getDriverOption(), host.getName(), host.getPhone(),
                            vehicle.getOwnerId(), vehicle.getSubmittedAt());
                })
                .toList();
    }

    @Transactional
    public OwnedVehicle approve(UUID vehicleId) {
        RentalVehicle vehicle = find(vehicleId);
        vehicle.approve(clock.instant());
        events.publish(Topics.RENTAL_EVENTS, new VehicleApproved(vehicle.getId(), vehicle.getOwnerId(), vehicle.getTitle(),
                vehicle.getSlug()));
        return OwnedVehicle.of(vehicle);
    }

    @Transactional
    public OwnedVehicle reject(UUID vehicleId, String reason) {
        RentalVehicle vehicle = find(vehicleId);
        vehicle.reject(reason);
        events.publish(Topics.RENTAL_EVENTS, new VehicleRejected(vehicle.getId(), vehicle.getOwnerId(), vehicle.getTitle(),
                vehicle.getStatusReason()));
        return OwnedVehicle.of(vehicle);
    }

    @Transactional
    public OwnedVehicle suspend(UUID vehicleId, String reason) {
        RentalVehicle vehicle = find(vehicleId);
        vehicle.suspend(reason);
        events.publish(Topics.RENTAL_EVENTS, new VehicleSuspended(vehicle.getId(), vehicle.getOwnerId(), vehicle.getTitle(),
                vehicle.getStatusReason()));
        return OwnedVehicle.of(vehicle);
    }

    @Transactional
    public OwnedVehicle reinstate(UUID vehicleId) {
        RentalVehicle vehicle = find(vehicleId);
        vehicle.reinstate();
        return OwnedVehicle.of(vehicle);
    }

    private RentalVehicle find(UUID vehicleId) {
        return vehicles.findById(vehicleId).orElseThrow(() -> new NotFoundException("Vehicle", vehicleId));
    }

    private RatingView rating(RentalVehicle vehicle) {
        Map<Integer, Long> stars = new TreeMap<>();
        for (int star = 1; star <= 5; star++) {
            stars.put(star, 0L);
        }
        for (Object[] row : reviews.countByStars(vehicle.getId())) {
            stars.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
        }
        return new RatingView(vehicle.getRatingAverage(), vehicle.getRatingCount(), stars);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(RentalVehicle.ZONE));
    }

    static String cover(RentalVehicle vehicle) {
        return vehicle.getPhotos().isEmpty() ? null : vehicle.getPhotos().getFirst();
    }

    /** A vehicle as a card, with how far it is when the search had a point. */
    static VehicleCard card(RentalVehicle v, Host host, Double distanceKm) {
        return new VehicleCard(v.getId(), v.getSlug(), v.getTitle(), v.getCategory(), v.getMake(), v.getModel(), v.getYear(),
                v.getTransmission(), v.getFuel(), v.getSeats(), v.isAirConditioned(), cover(v), v.getCity(), v.getLatitude(),
                v.getLongitude(), distanceKm, v.getDailyRate(), v.getDriverOption(), v.getDriverDailyRate(),
                v.getRatingAverage(), v.getRatingCount(), host.getName(), host.getSlug());
    }
}
