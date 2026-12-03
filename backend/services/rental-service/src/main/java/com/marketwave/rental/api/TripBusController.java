package com.marketwave.rental.api;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.RentalViews.BusyDays;
import com.marketwave.rental.application.RentalViews.ReviewPage;
import com.marketwave.rental.application.TripBusService;
import com.marketwave.rental.application.TripReviewService;
import com.marketwave.rental.application.TripViews.BusDetail;
import com.marketwave.rental.application.TripViews.BusRef;
import com.marketwave.rental.application.TripViews.BusSearchResult;
import com.marketwave.rental.application.TripViews.BusSummary;
import com.marketwave.rental.application.TripViews.CrewView;
import com.marketwave.rental.application.TripViews.OwnedBus;
import com.marketwave.rental.application.TripViews.TripStats;
import com.marketwave.rental.application.port.TripBusSearch;
import com.marketwave.rental.domain.Amenity;
import com.marketwave.rental.domain.CrewMember;
import com.marketwave.rental.domain.CrewRole;
import com.marketwave.rental.domain.TripBus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Trip buses and the crews that drive them: the operator's side and everyone's. */
@RestController
@RequestMapping("/api/v1/rentals")
@Tag(name = "Trip buses")
public class TripBusController {

    /** @param version on an edit, the version the operator started from */
    public record BusRequest(String name, String make, String model, int year, int seats, String layout,
                             Set<Amenity> amenities, List<String> photos, String description, String insurance,
                             String routePermit, LocalDate lastServiceOn, String city, double latitude, double longitude,
                             BigDecimal perKmRate, int minKmPerDay, BigDecimal crewAllowance, String overnightNote,
                             UUID driverId, UUID conductorId, Long version) {

        TripBus.Profile toProfile() {
            return new TripBus.Profile(name, make, model, year, seats, layout, amenities, photos, description, insurance,
                    routePermit, lastServiceOn, city, latitude, longitude, perKmRate, minKmPerDay, crewAllowance, overnightNote,
                    driverId, conductorId);
        }
    }

    public record CrewRequest(CrewRole role, String name, String photoUrl, int yearsExperience, Integer busYears,
                              String licenceClass, Integer accidentFreeYears, boolean firstAidTrained, String languages,
                              String regions, String about) {

        CrewMember.Profile toProfile() {
            return new CrewMember.Profile(role, name, photoUrl, yearsExperience, busYears, licenceClass, accidentFreeYears,
                    firstAidTrained, languages, regions, about);
        }
    }

    private final TripBusService buses;
    private final TripReviewService reviews;
    private final TripBusSearch search;

    public TripBusController(TripBusService buses, TripReviewService reviews, TripBusSearch search) {
        this.buses = buses;
        this.reviews = reviews;
        this.search = search;
    }

    // ── Anyone ──

    @GetMapping("/trip-buses")
    @Operation(summary = "Approved buses near a town (or across the country), free on the trip's days, big enough for the group")
    BusSearchResult search(@RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng,
                           @RequestParam(defaultValue = "50") double radiusKm,
                           @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
                           @RequestParam(required = false) Integer seats,
                           @RequestParam(required = false) Set<Amenity> amenities,
                           @RequestParam(required = false) BigDecimal maxPerKm,
                           @RequestParam(required = false) String q,
                           @RequestParam(defaultValue = "distance") String sort,
                           @RequestParam(defaultValue = "0") int page,
                           @RequestParam(defaultValue = "18") int size) {
        if ((lat == null) != (lng == null)) {
            throw new BadRequestException("INVALID_POINT", "Send both lat and lng, or neither");
        }
        if ((from == null) != (to == null) || (from != null && to.isBefore(from))) {
            throw new BadRequestException("INVALID_DATES", "Send the trip's first day and a last day on or after it");
        }
        TripBusSearch.Sort order = switch (sort.toLowerCase()) {
            case "price" -> TripBusSearch.Sort.PRICE;
            case "rating" -> TripBusSearch.Sort.RATING;
            case "seats" -> TripBusSearch.Sort.SEATS;
            default -> TripBusSearch.Sort.DISTANCE;
        };
        return search.search(new TripBusSearch.Query(lat, lng, Math.clamp(radiusKm, 1, 300), from, to, seats, amenities,
                maxPerKm, q, order, Math.max(0, page), Math.clamp(size, 1, 60)));
    }

    @GetMapping("/trip-buses/stats")
    @Operation(summary = "The trip planner in numbers: buses taking trips, operators, seats and towns")
    TripStats stats() {
        return buses.stats();
    }

    @GetMapping("/trip-buses/{slug}")
    @Operation(summary = "A bus's page with its driver and conductor", description = "Before approval, only its operator and staff see it.")
    BusDetail detail(@PathVariable String slug, Optional<AuthenticatedUser> viewer) {
        return buses.detail(slug, viewer.orElse(null));
    }

    @GetMapping("/trip-buses/by-id/{id}")
    @Operation(summary = "A bus's name, operator and picture, for conversations about it")
    BusRef ref(@PathVariable UUID id) {
        return buses.ref(id);
    }

    @GetMapping("/trip-buses/{id}/busy")
    @Operation(summary = "The days a bus is booked for trips between two days, for its calendar")
    List<BusyDays> busy(@PathVariable UUID id, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return buses.busy(id, from, to);
    }

    @GetMapping("/trip-buses/{slug}/reviews")
    @Operation(summary = "A bus's reviews, newest first")
    ReviewPage reviews(@PathVariable String slug, @RequestParam(defaultValue = "0") int page, Optional<AuthenticatedUser> viewer) {
        return reviews.page(slug, page, viewer.orElse(null));
    }

    // ── Operators: buses ──

    @PostMapping("/trip-buses")
    @Operation(summary = "List a bus with its crew", description = "It shows in the search once an admin approves it.")
    ResponseEntity<OwnedBus> create(AuthenticatedUser owner, @Valid @RequestBody BusRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(buses.create(owner, body.toProfile()));
    }

    @GetMapping("/trip-buses/mine")
    List<BusSummary> mine(AuthenticatedUser owner) {
        return buses.mine(owner);
    }

    @GetMapping("/trip-buses/{id}/manage")
    OwnedBus manage(AuthenticatedUser owner, @PathVariable UUID id) {
        return buses.manage(owner, id);
    }

    @PutMapping("/trip-buses/{id}")
    @Operation(summary = "Edit a bus", description = "Send the version you started from; a newer one is a 409.")
    OwnedBus update(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody BusRequest body) {
        if (body.version() == null) {
            throw new BadRequestException("VERSION_REQUIRED", "Send the bus's version with the edit");
        }
        return buses.update(owner, id, body.version(), body.toProfile());
    }

    @PostMapping("/trip-buses/{id}/resubmit")
    @Operation(summary = "Send a turned-down bus for review again")
    OwnedBus resubmit(AuthenticatedUser owner, @PathVariable UUID id) {
        return buses.resubmit(owner, id);
    }

    @PostMapping("/trip-buses/{id}/pause")
    @Operation(summary = "Take the bus off the search for a while")
    OwnedBus pause(AuthenticatedUser owner, @PathVariable UUID id) {
        return buses.pause(owner, id, true);
    }

    @PostMapping("/trip-buses/{id}/resume")
    OwnedBus resume(AuthenticatedUser owner, @PathVariable UUID id) {
        return buses.pause(owner, id, false);
    }

    // ── Operators: crew ──

    @GetMapping("/crew")
    @Operation(summary = "The operator's drivers and conductors")
    List<CrewView> crew(AuthenticatedUser owner) {
        return buses.crew(owner);
    }

    @PostMapping("/crew")
    ResponseEntity<CrewView> addCrew(AuthenticatedUser owner, @Valid @RequestBody CrewRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(buses.addCrew(owner, body.toProfile()));
    }

    @PutMapping("/crew/{id}")
    CrewView updateCrew(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody CrewRequest body) {
        return buses.updateCrew(owner, id, body.toProfile());
    }

    @DeleteMapping("/crew/{id}")
    @Operation(summary = "Remove a crew member", description = "Not while they're a bus's driver or conductor.")
    ResponseEntity<Void> removeCrew(AuthenticatedUser owner, @PathVariable UUID id) {
        buses.removeCrew(owner, id);
        return ResponseEntity.noContent().build();
    }
}
