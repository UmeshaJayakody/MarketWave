package com.marketwave.rental.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.RentalViews.BusyDays;
import com.marketwave.rental.application.RentalViews.HostView;
import com.marketwave.rental.application.TripViews.BusCard;
import com.marketwave.rental.application.TripViews.BusDetail;
import com.marketwave.rental.application.TripViews.BusRef;
import com.marketwave.rental.application.TripViews.BusSummary;
import com.marketwave.rental.application.TripViews.CrewView;
import com.marketwave.rental.application.TripViews.OwnedBus;
import com.marketwave.rental.application.TripViews.PendingBus;
import com.marketwave.rental.application.TripViews.TripStats;
import com.marketwave.rental.domain.CrewMember;
import com.marketwave.rental.domain.CrewMemberRepository;
import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostRepository;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.TripBus;
import com.marketwave.rental.domain.TripBusRepository;
import com.marketwave.rental.domain.TripRequest;
import com.marketwave.rental.domain.TripRequestRepository;
import com.marketwave.rental.domain.VehicleStatus;
import com.marketwave.rental.domain.event.TripBusApproved;
import com.marketwave.rental.domain.event.TripBusRejected;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Trip buses and their crews: operators (rental owners) keep their drivers and conductors and
 * list buses, each with its crew; an admin approves each bus once; anyone reads the approved
 * ones and the days they're booked.
 */
@Service
public class TripBusService {

    private final TripBusRepository buses;
    private final CrewMemberRepository crew;
    private final HostRepository hosts;
    private final TripRequestRepository requests;
    private final DomainEventPublisher events;
    private final Clock clock;

    public TripBusService(TripBusRepository buses, CrewMemberRepository crew, HostRepository hosts, TripRequestRepository requests,
                          DomainEventPublisher events, Clock clock) {
        this.buses = buses;
        this.crew = crew;
        this.hosts = hosts;
        this.requests = requests;
        this.events = events;
        this.clock = clock;
    }

    // ── Crew ────────────────────────────────────────────────────────────────────────────

    /** The operator's crew; none before they have a rental profile (pages ask before it exists). */
    @Transactional(readOnly = true)
    public List<CrewView> crew(AuthenticatedUser owner) {
        return hosts.findByUserId(owner.id())
                .map(host -> crew.findByHostIdOrderByRoleAscNameAsc(host.getId()).stream().map(CrewView::of).toList())
                .orElse(List.of());
    }

    @Transactional
    public CrewView addCrew(AuthenticatedUser owner, CrewMember.Profile profile) {
        return CrewView.of(crew.save(new CrewMember(host(owner).getId(), profile)));
    }

    @Transactional
    public CrewView updateCrew(AuthenticatedUser owner, UUID crewId, CrewMember.Profile profile) {
        CrewMember member = ownCrew(owner, crewId);
        if (member.getRole() != profile.role() && buses.existsByDriverIdOrConductorId(crewId, crewId)) {
            throw new BusinessRuleException("CREW_ON_BUS", "Give the bus another crew member before changing this one's role");
        }
        member.update(profile);
        return CrewView.of(member);
    }

    @Transactional
    public void removeCrew(AuthenticatedUser owner, UUID crewId) {
        CrewMember member = ownCrew(owner, crewId);
        if (buses.existsByDriverIdOrConductorId(crewId, crewId)) {
            throw new BusinessRuleException("CREW_ON_BUS", "This person is a bus's crew. Give the bus someone else first.");
        }
        crew.delete(member);
    }

    private CrewMember ownCrew(AuthenticatedUser owner, UUID crewId) {
        Host host = host(owner);
        return crew.findById(crewId).filter(member -> member.getHostId().equals(host.getId()))
                .orElseThrow(() -> new NotFoundException("Crew member", crewId));
    }

    // ── Buses ───────────────────────────────────────────────────────────────────────────

    /** A new bus with its crew, sent for an admin's approval. */
    @Transactional
    public OwnedBus create(AuthenticatedUser owner, TripBus.Profile profile) {
        Host host = host(owner);
        TripBus bus = new TripBus(host, HostService.slugOf(profile.name() + " " + profile.city()), profile,
                crewOf(host, profile.driverId()), crewOf(host, profile.conductorId()), clock.instant());
        return OwnedBus.of(buses.save(bus));
    }

    @Transactional
    public OwnedBus update(AuthenticatedUser owner, UUID busId, long version, TripBus.Profile profile) {
        TripBus bus = owned(owner, busId);
        if (bus.getVersion() != version) {
            throw new ConflictException("BUS_CHANGED", "This bus changed since you opened it. Reload and try again.");
        }
        Host host = host(owner);
        bus.update(profile, crewOf(host, profile.driverId()), crewOf(host, profile.conductorId()), clock.instant());
        buses.flush();
        return OwnedBus.of(bus);
    }

    @Transactional
    public OwnedBus resubmit(AuthenticatedUser owner, UUID busId) {
        TripBus bus = owned(owner, busId);
        bus.resubmit(clock.instant());
        return OwnedBus.of(bus);
    }

    @Transactional
    public OwnedBus pause(AuthenticatedUser owner, UUID busId, boolean paused) {
        TripBus bus = owned(owner, busId);
        if (paused) {
            bus.pause();
        } else {
            bus.resume();
        }
        return OwnedBus.of(bus);
    }

    @Transactional(readOnly = true)
    public List<BusSummary> mine(AuthenticatedUser owner) {
        Map<UUID, Long> waiting = requests.findForOwner(owner.id(), List.of(TripRequest.Status.REQUESTED), today(), Limit.of(500))
                .stream().collect(Collectors.groupingBy(TripRequest::getBusId, Collectors.counting()));
        return buses.findByOwnerIdOrderByCreatedAtDesc(owner.id()).stream()
                .map(bus -> new BusSummary(bus.getId(), bus.getSlug(), bus.getName(), bus.getSeats(), cover(bus), bus.getStatus(),
                        bus.getStatusReason(), waiting.getOrDefault(bus.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public OwnedBus manage(AuthenticatedUser owner, UUID busId) {
        return OwnedBus.of(owned(owner, busId));
    }

    TripBus owned(AuthenticatedUser user, UUID busId) {
        TripBus bus = buses.findById(busId).orElseThrow(() -> new NotFoundException("Bus", busId));
        if (!bus.isOwnedBy(user.id())) {
            throw new NotFoundException("Bus", busId);
        }
        return bus;
    }

    // ── Everyone ────────────────────────────────────────────────────────────────────────

    /** A bus's page with its crew. Not approved: only its operator (and staff) may look. */
    @Transactional(readOnly = true)
    public BusDetail detail(String slug, AuthenticatedUser viewer) {
        TripBus bus = buses.findBySlug(slug).orElseThrow(() -> new NotFoundException("Bus", slug));
        boolean mayPreview = viewer != null && (bus.isOwnedBy(viewer.id()) || viewer.isStaff());
        if (!bus.isVisible() && !mayPreview) {
            throw new NotFoundException("Bus", slug);
        }
        Host host = hosts.findById(bus.getHostId()).orElseThrow();
        return new BusDetail(bus.getId(), bus.getSlug(), bus.getName(), bus.getMake(), bus.getModel(), bus.getYear(), bus.getSeats(),
                bus.getLayout(), bus.getAmenities(), bus.getPhotos(), bus.getDescription(), bus.getInsurance(), bus.getRoutePermit(),
                bus.getLastServiceOn(), bus.getCity(), bus.getLatitude(), bus.getLongitude(), bus.getPerKmRate(),
                bus.getMinKmPerDay(), bus.getCrewAllowance(), bus.getOvernightNote(),
                CrewView.of(crew.findById(bus.getDriverId()).orElseThrow()),
                CrewView.of(crew.findById(bus.getConductorId()).orElseThrow()), bus.getStatus(), bus.getRatingAverage(),
                bus.getRatingCount(), HostView.of(host), bus.getOwnerId());
    }

    @Transactional(readOnly = true)
    public TripStats stats() {
        TripBusRepository.Stats stats = buses.stats();
        return new TripStats(stats.getBuses(), stats.getOperators(), stats.getSeats(), stats.getTowns());
    }

    /** What chat-service needs to name a bus in a conversation. */
    @Transactional(readOnly = true)
    public BusRef ref(UUID busId) {
        TripBus bus = buses.findById(busId).orElseThrow(() -> new NotFoundException("Bus", busId));
        Host host = hosts.findById(bus.getHostId()).orElseThrow();
        return new BusRef(bus.getId(), bus.getOwnerId(), bus.getName(), bus.getSlug(), cover(bus), bus.getPerKmRate(), host.getName(),
                bus.isVisible());
    }

    /** The days a bus is booked for trips between two days (no traveller details). */
    @Transactional(readOnly = true)
    public List<BusyDays> busy(UUID busId, LocalDate from, LocalDate to) {
        TripBus bus = buses.findById(busId).filter(TripBus::isVisible).orElseThrow(() -> new NotFoundException("Bus", busId));
        if (from == null || to == null || to.isBefore(from) || from.plusDays(400).isBefore(to)) {
            throw new BadRequestException("INVALID_RANGE", "Ask for up to 400 days at a time");
        }
        List<BusyDays> ranges = new ArrayList<>();
        requests.findConfirmedOverlapping(bus.getId(), from, to)
                .forEach(request -> ranges.add(new BusyDays(request.getStartsOn(), request.getEndsOn(), "TAKEN")));
        return ranges;
    }

    // ── Staff ───────────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<PendingBus> pending() {
        return buses.findByStatusOrderBySubmittedAtAsc(VehicleStatus.PENDING, Limit.of(100)).stream()
                .map(bus -> {
                    Host host = hosts.findById(bus.getHostId()).orElseThrow();
                    return new PendingBus(bus.getId(), bus.getSlug(), bus.getName(), bus.getMake(), bus.getModel(), bus.getYear(),
                            bus.getSeats(), bus.getCity(), cover(bus), host.getName(), host.getPhone(),
                            crew.findById(bus.getDriverId()).map(CrewMember::getName).orElse(null),
                            crew.findById(bus.getConductorId()).map(CrewMember::getName).orElse(null), bus.getSubmittedAt());
                })
                .toList();
    }

    @Transactional
    public OwnedBus approve(UUID busId) {
        TripBus bus = find(busId);
        bus.approve(clock.instant());
        events.publish(Topics.RENTAL_EVENTS, new TripBusApproved(bus.getId(), bus.getOwnerId(), bus.getName(), bus.getSlug()));
        return OwnedBus.of(bus);
    }

    @Transactional
    public OwnedBus reject(UUID busId, String reason) {
        TripBus bus = find(busId);
        bus.reject(reason);
        events.publish(Topics.RENTAL_EVENTS, new TripBusRejected(bus.getId(), bus.getOwnerId(), bus.getName(),
                bus.getStatusReason(), false));
        return OwnedBus.of(bus);
    }

    @Transactional
    public OwnedBus suspend(UUID busId, String reason) {
        TripBus bus = find(busId);
        bus.suspend(reason);
        events.publish(Topics.RENTAL_EVENTS, new TripBusRejected(bus.getId(), bus.getOwnerId(), bus.getName(),
                bus.getStatusReason(), true));
        return OwnedBus.of(bus);
    }

    @Transactional
    public OwnedBus reinstate(UUID busId) {
        TripBus bus = find(busId);
        bus.reinstate();
        return OwnedBus.of(bus);
    }

    private TripBus find(UUID busId) {
        return buses.findById(busId).orElseThrow(() -> new NotFoundException("Bus", busId));
    }

    private Host host(AuthenticatedUser owner) {
        return hosts.findByUserId(owner.id()).orElseThrow(() ->
                new BusinessRuleException("PROFILE_REQUIRED", "Set up your rental profile before adding buses or crew"));
    }

    private CrewMember crewOf(Host host, UUID crewId) {
        if (crewId == null) {
            throw new BadRequestException("INVALID_BUS", "Choose the bus's driver and conductor");
        }
        return crew.findById(crewId).filter(member -> member.getHostId().equals(host.getId()))
                .orElseThrow(() -> new BusinessRuleException("INVALID_CREW", "Choose your own driver and conductor"));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(RentalVehicle.ZONE));
    }

    static BusCard card(TripBus bus, Host host, CrewMember driver, Double distanceKm) {
        return new BusCard(bus.getId(), bus.getSlug(), bus.getName(), bus.getMake(), bus.getModel(), bus.getYear(), bus.getSeats(),
                bus.getLayout(), bus.getAmenities(), cover(bus), bus.getCity(), bus.getLatitude(), bus.getLongitude(), distanceKm,
                bus.getPerKmRate(), bus.getRatingAverage(), bus.getRatingCount(), host.getName(), host.getSlug(), driver.getName(),
                driver.getYearsExperience());
    }

    static String cover(TripBus bus) {
        return bus.getPhotos().isEmpty() ? null : bus.getPhotos().getFirst();
    }
}
