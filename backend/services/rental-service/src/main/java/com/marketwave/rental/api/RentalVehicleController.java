package com.marketwave.rental.api;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.BookingService;
import com.marketwave.rental.application.RentalViews.BlockView;
import com.marketwave.rental.application.RentalViews.BusyDays;
import com.marketwave.rental.application.RentalViews.OwnedVehicle;
import com.marketwave.rental.application.RentalViews.QuoteView;
import com.marketwave.rental.application.RentalViews.SearchResult;
import com.marketwave.rental.application.RentalViews.VehicleDetail;
import com.marketwave.rental.application.RentalViews.VehicleRef;
import com.marketwave.rental.application.RentalViews.VehicleSummary;
import com.marketwave.rental.application.VehicleService;
import com.marketwave.rental.application.port.RentalSearch;
import com.marketwave.rental.domain.DriverOption;
import com.marketwave.rental.domain.Fuel;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.Transmission;
import com.marketwave.rental.domain.VehicleCategory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/rentals/vehicles")
@Tag(name = "Rental vehicles")
public class RentalVehicleController {

    /** @param version on an edit, the version the owner started from */
    public record VehicleRequest(String title, VehicleCategory category, String make, String model, int year,
                                 Transmission transmission, Fuel fuel, int seats, Integer luggage, boolean airConditioned,
                                 List<String> features, List<String> photos, String description, String city,
                                 double latitude, double longitude, BigDecimal dailyRate, BigDecimal weeklyRate,
                                 Integer kmPerDay, BigDecimal extraKmRate, BigDecimal deposit, DriverOption driverOption,
                                 BigDecimal driverDailyRate, Integer minAge, Integer licenceYears, String rules, int minDays,
                                 int maxDays, Long version) {

        RentalVehicle.Profile toProfile() {
            return new RentalVehicle.Profile(title, category, make, model, year, transmission, fuel, seats, luggage,
                    airConditioned, features, photos, description, city, latitude, longitude, dailyRate, weeklyRate, kmPerDay,
                    extraKmRate, deposit, driverOption, driverDailyRate, minAge, licenceYears, rules, minDays, maxDays);
        }
    }

    public record BlockRequest(@NotNull LocalDate startsOn, @NotNull LocalDate endsOn, @Size(max = 200) String note) {
    }

    private final VehicleService vehicles;
    private final BookingService bookings;
    private final RentalSearch search;

    public RentalVehicleController(VehicleService vehicles, BookingService bookings, RentalSearch search) {
        this.vehicles = vehicles;
        this.bookings = bookings;
        this.search = search;
    }

    // ── Anyone ──

    @GetMapping
    @Operation(summary = "Approved vehicles near a point (or across the country), free on some days, filtered and sorted")
    SearchResult search(@RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng,
                        @RequestParam(defaultValue = "25") double radiusKm,
                        @RequestParam(required = false) VehicleCategory category,
                        @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
                        @RequestParam(defaultValue = "ANY") RentalSearch.Driver driver,
                        @RequestParam(required = false) Integer seats,
                        @RequestParam(required = false) Transmission transmission,
                        @RequestParam(required = false) BigDecimal maxRate,
                        @RequestParam(required = false) String q,
                        @RequestParam(defaultValue = "distance") String sort,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "18") int size) {
        if ((lat == null) != (lng == null)) {
            throw new BadRequestException("INVALID_POINT", "Send both lat and lng, or neither");
        }
        if ((from == null) != (to == null) || (from != null && to.isBefore(from))) {
            throw new BadRequestException("INVALID_DATES", "Send a pickup day and a return day on or after it");
        }
        RentalSearch.Sort order = switch (sort.toLowerCase()) {
            case "price" -> RentalSearch.Sort.PRICE;
            case "rating" -> RentalSearch.Sort.RATING;
            default -> RentalSearch.Sort.DISTANCE;
        };
        return search.search(new RentalSearch.Query(lat, lng, Math.clamp(radiusKm, 1, 300), category, from, to, driver,
                seats, transmission, maxRate, q, order, Math.max(0, page), Math.clamp(size, 1, 60)));
    }

    @GetMapping("/{slug}")
    @Operation(summary = "A vehicle's page", description = "Before approval, only its owner and staff see it.")
    VehicleDetail detail(@PathVariable String slug, Optional<AuthenticatedUser> viewer) {
        return vehicles.detail(slug, viewer.orElse(null));
    }

    @GetMapping("/by-id/{id}")
    @Operation(summary = "A vehicle's name, owner and picture, for conversations about it")
    VehicleRef ref(@PathVariable UUID id) {
        return vehicles.ref(id);
    }

    @GetMapping("/{id}/busy")
    @Operation(summary = "The days a vehicle is taken between two days, for its calendar")
    List<BusyDays> busy(@PathVariable UUID id, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return vehicles.busy(id, from, to);
    }

    @GetMapping("/{id}/quote")
    @Operation(summary = "The price of some days, with or without the owner's driver")
    QuoteView quote(@PathVariable UUID id, @RequestParam LocalDate from, @RequestParam LocalDate to,
                    @RequestParam(defaultValue = "false") boolean withDriver) {
        return bookings.quote(id, from, to, withDriver);
    }

    // ── Owners ──

    @PostMapping
    @Operation(summary = "List a vehicle", description = "It shows in the search once an admin approves it.")
    ResponseEntity<OwnedVehicle> create(AuthenticatedUser owner, @Valid @RequestBody VehicleRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehicles.create(owner, body.toProfile()));
    }

    @GetMapping("/mine")
    List<VehicleSummary> mine(AuthenticatedUser owner) {
        return vehicles.mine(owner);
    }

    @GetMapping("/{id}/manage")
    OwnedVehicle manage(AuthenticatedUser owner, @PathVariable UUID id) {
        return vehicles.manage(owner, id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit a vehicle", description = "Send the version you started from; a newer one is a 409.")
    OwnedVehicle update(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody VehicleRequest body) {
        if (body.version() == null) {
            throw new BadRequestException("VERSION_REQUIRED", "Send the vehicle's version with the edit");
        }
        return vehicles.update(owner, id, body.version(), body.toProfile());
    }

    @PostMapping("/{id}/resubmit")
    @Operation(summary = "Send a turned-down vehicle for review again")
    OwnedVehicle resubmit(AuthenticatedUser owner, @PathVariable UUID id) {
        return vehicles.resubmit(owner, id);
    }

    @PostMapping("/{id}/pause")
    @Operation(summary = "Take the vehicle off the search for a while")
    OwnedVehicle pause(AuthenticatedUser owner, @PathVariable UUID id) {
        return vehicles.pause(owner, id, true);
    }

    @PostMapping("/{id}/resume")
    OwnedVehicle resume(AuthenticatedUser owner, @PathVariable UUID id) {
        return vehicles.pause(owner, id, false);
    }

    @GetMapping("/{id}/blocks")
    @Operation(summary = "Days the owner keeps the vehicle back, from today on")
    List<BlockView> blocks(AuthenticatedUser owner, @PathVariable UUID id) {
        return vehicles.blocks(owner, id);
    }

    @PostMapping("/{id}/blocks")
    ResponseEntity<BlockView> block(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody BlockRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehicles.block(owner, id, body.startsOn(), body.endsOn(), body.note()));
    }

    @DeleteMapping("/{id}/blocks/{blockId}")
    ResponseEntity<Void> unblock(AuthenticatedUser owner, @PathVariable UUID id, @PathVariable UUID blockId) {
        vehicles.unblock(owner, id, blockId);
        return ResponseEntity.noContent().build();
    }
}
