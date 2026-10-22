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
import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostRepository;
import com.marketwave.rental.domain.RentalReviewRepository;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.RentalVehicleRepository;
import com.marketwave.rental.domain.VehicleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Owners' profiles: one per account, edited by its owner, shown to everyone once a vehicle is approved. */
@Service
public class HostService {

    private final HostRepository hosts;
    private final RentalVehicleRepository vehicles;
    private final RentalReviewRepository reviews;

    public HostService(HostRepository hosts, RentalVehicleRepository vehicles, RentalReviewRepository reviews) {
        this.hosts = hosts;
        this.vehicles = vehicles;
        this.reviews = reviews;
    }

    /** The signed-in owner's profile; a 404 until they have made one. */
    @Transactional(readOnly = true)
    public OwnedHost mine(AuthenticatedUser user) {
        return OwnedHost.of(hostOf(user));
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

    /** An owner's page: shown once they have a vehicle on the search. */
    @Transactional(readOnly = true)
    public HostPage page(String slug) {
        Host host = hosts.findBySlug(slug).orElseThrow(() -> new NotFoundException("Owner", slug));
        List<RentalVehicle> listed = vehicles.findByHostIdAndStatusOrderByApprovedAtDesc(host.getId(), VehicleStatus.APPROVED);
        if (listed.isEmpty()) {
            throw new NotFoundException("Owner", slug);
        }
        Map<UUID, RentalVehicle> byId = listed.stream().collect(Collectors.toMap(RentalVehicle::getId, Function.identity()));
        List<ReviewView> latest = reviews.findByHostIdAndHiddenFalseOrderByCreatedAtDesc(host.getId(), PageRequest.of(0, 10))
                .stream().map(review -> ReviewView.of(review,
                        byId.containsKey(review.getVehicleId()) ? byId.get(review.getVehicleId()).getTitle() : null, null))
                .toList();
        return new HostPage(HostView.of(host), listed.stream().map(vehicle -> VehicleService.card(vehicle, host, null)).toList(),
                latest);
    }

    /** Owners with a vehicle on the search, best rated first, perhaps in one town. */
    @Transactional(readOnly = true)
    public HostDirectory directory(String city, int page) {
        Page<Host> found = hosts.findListed(city == null || city.isBlank() ? null : city.strip(), PageRequest.of(Math.max(0, page), 24));
        return new HostDirectory(found.stream().map(host -> new HostCard(host.getId(), host.getSlug(), host.getName(),
                        host.getKind(), host.getLogoUrl(), host.getCoverUrl(), host.getCity(), host.getRatingAverage(),
                        host.getRatingCount(), vehicles.findByHostIdAndStatusOrderByApprovedAtDesc(host.getId(),
                                VehicleStatus.APPROVED).size()))
                .toList(), found.getNumber(), found.hasNext());
    }

    Host hostOf(AuthenticatedUser user) {
        return hosts.findByUserId(user.id()).orElseThrow(() -> new NotFoundException("Rental profile", user.id()));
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
