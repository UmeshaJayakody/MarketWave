package com.marketwave.rental.application;

import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.RentalViews.HostCard;
import com.marketwave.rental.application.RentalViews.HostDirectory;
import com.marketwave.rental.application.RentalViews.HostPage;
import com.marketwave.rental.application.RentalViews.HostView;
import com.marketwave.rental.application.RentalViews.OwnedHost;
import com.marketwave.rental.application.RentalViews.ReviewView;
import com.marketwave.rental.domain.CrewMemberRepository;
import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostRepository;
import com.marketwave.rental.domain.RentalReviewRepository;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.RentalVehicleRepository;
import com.marketwave.rental.domain.TripBus;
import com.marketwave.rental.domain.TripBusRepository;
import com.marketwave.rental.domain.TripReviewRepository;
import com.marketwave.rental.domain.VehicleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/** Owners' profiles: one per account, edited by its owner, shown to everyone once a vehicle is approved. */
@Service
public class HostService {

    private final HostRepository hosts;
    private final RentalVehicleRepository vehicles;
    private final RentalReviewRepository reviews;
    private final TripBusRepository buses;
    private final CrewMemberRepository crew;
    private final TripReviewRepository busReviews;

    public HostService(HostRepository hosts, RentalVehicleRepository vehicles, RentalReviewRepository reviews,
                       TripBusRepository buses, CrewMemberRepository crew, TripReviewRepository busReviews) {
        this.hosts = hosts;
        this.vehicles = vehicles;
        this.reviews = reviews;
        this.buses = buses;
        this.crew = crew;
        this.busReviews = busReviews;
    }

    /** The signed-in owner's profile; empty until they have made one. */
    @Transactional(readOnly = true)
    public Optional<OwnedHost> mine(AuthenticatedUser user) {
        return hosts.findByUserId(user.id()).map(OwnedHost::of);
    }

    /**
     * Creates the profile, or saves an edit to it. {@code version}, on an edit, is the one the
     * owner started from: if the profile changed in between, the edit is refused.
     */
    @Transactional
    public OwnedHost save(AuthenticatedUser user, Host.Profile profile, Long version) {
        Host host = hosts.findByUserId(user.id()).orElse(null);
        if (host == null) {
            return OwnedHost.of(hosts.save(new Host(user.id(), slugOf(profile.name() + " " + profile.city()), profile)));
        }
        if (version != null && host.getVersion() != version.longValue()) {
            throw new ConflictException("PROFILE_CHANGED", "Your profile changed since you opened it. Reload and try again.");
        }
        host.update(profile);
        return OwnedHost.of(host);
    }

    /** An owner's page: shown once they have a vehicle or a trip bus on the search. */
    @Transactional(readOnly = true)
    public HostPage page(String slug) {
        Host host = hosts.findBySlug(slug).orElseThrow(() -> new NotFoundException("Owner", slug));
        List<RentalVehicle> listed = vehicles.findByHostIdAndStatusOrderByApprovedAtDesc(host.getId(), VehicleStatus.APPROVED);
        List<TripBus> listedBuses = buses.findByHostIdAndStatusOrderByApprovedAtDesc(host.getId(), VehicleStatus.APPROVED);
        if (listed.isEmpty() && listedBuses.isEmpty()) {
            throw new NotFoundException("Owner", slug);
        }
        Map<UUID, String> titles = new HashMap<>();
        listed.forEach(vehicle -> titles.put(vehicle.getId(), vehicle.getTitle()));
        listedBuses.forEach(bus -> titles.put(bus.getId(), bus.getName()));
        PageRequest latest = PageRequest.of(0, 10);
        List<ReviewView> reviewed = Stream.concat(
                        reviews.findByHostIdAndHiddenFalseOrderByCreatedAtDesc(host.getId(), latest).stream()
                                .map(review -> ReviewView.of(review, titles.get(review.getVehicleId()), null)),
                        busReviews.findByHostIdAndHiddenFalseOrderByCreatedAtDesc(host.getId(), latest).stream()
                                .map(review -> TripViews.review(review, titles.get(review.getBusId()), null)))
                .sorted(Comparator.comparing(ReviewView::createdAt).reversed())
                .limit(10)
                .toList();
        return new HostPage(HostView.of(host), listed.stream().map(vehicle -> VehicleService.card(vehicle, host, null)).toList(),
                listedBuses.stream().map(bus -> TripBusService.card(bus, host, crew.findById(bus.getDriverId()).orElseThrow(), null))
                        .toList(),
                reviewed);
    }

    /** Owners with a vehicle on the search, best rated first, perhaps in one town. */
    @Transactional(readOnly = true)
    public HostDirectory directory(String city, int page) {
        PageRequest request = PageRequest.of(Math.max(0, page), 24);
        Page<Host> found = city == null || city.isBlank() ? hosts.findListed(request) : hosts.findListedIn(city.strip(), request);
        return new HostDirectory(found.stream().map(host -> new HostCard(host.getId(), host.getSlug(), host.getName(),
                        host.getKind(), host.getLogoUrl(), host.getCoverUrl(), host.getCity(), host.getRatingAverage(),
                        host.getRatingCount(), vehicles.findByHostIdAndStatusOrderByApprovedAtDesc(host.getId(),
                                VehicleStatus.APPROVED).size(),
                        buses.findByHostIdAndStatusOrderByApprovedAtDesc(host.getId(), VehicleStatus.APPROVED).size()))
                .toList(), found.getNumber(), found.hasNext());
    }

    /** "Kandy Car Rentals Kandy" -> "kandy-car-rentals-kandy" (the ID's end is added after it). */
    static String slugOf(String text) {
        String plain = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (plain.length() > 70) {
            plain = plain.substring(0, 70).replaceAll("-+$", "");
        }
        return plain.isEmpty() ? "rental" : plain;
    }
}
