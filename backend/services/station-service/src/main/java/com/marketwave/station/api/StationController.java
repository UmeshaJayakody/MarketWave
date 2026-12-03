package com.marketwave.station.api;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.station.application.OfferService;
import com.marketwave.station.application.StationMediaService;
import com.marketwave.station.application.StationMediaService.UploadTicket;
import com.marketwave.station.application.StationService;
import com.marketwave.station.application.StationViews.OfferView;
import com.marketwave.station.application.StationViews.OwnedStation;
import com.marketwave.station.application.StationViews.SearchResult;
import com.marketwave.station.application.StationViews.StationDetail;
import com.marketwave.station.application.StationViews.StationStats;
import com.marketwave.station.application.StationViews.StationSummary;
import com.marketwave.station.application.port.StationSearch;
import com.marketwave.station.domain.Connector;
import com.marketwave.station.domain.Offer;
import com.marketwave.station.domain.OpeningHours;
import com.marketwave.station.domain.StationProfile;
import com.marketwave.station.domain.StationType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/stations")
@Tag(name = "Stations")
public class StationController {

    public record ServiceRequest(String key, String name, String description, BigDecimal price, Integer minutes) {
    }

    public record ChargerRequest(Connector connector, BigDecimal powerKw, int howMany) {
    }

    /** @param day "MON".."SUN"; times "08:30" */
    public record HoursRequest(@NotBlank String day, @NotNull LocalTime opens, @NotNull LocalTime closes) {
    }

    /** @param version on an edit, the version the owner started from */
    public record ProfileRequest(String name, String description, Set<StationType> types, String phone, String whatsapp,
                                 String address, String city, double latitude, double longitude, String logoUrl,
                                 String coverUrl, List<String> photos, List<ServiceRequest> services,
                                 List<ChargerRequest> chargers, @Valid List<HoursRequest> hours, int bays,
                                 boolean bookingsOpen, int slotMinutes, Long version) {

        StationProfile toProfile() {
            List<StationProfile.Hours> days;
            try {
                days = hours == null ? List.of() : hours.stream()
                        .map(day -> new StationProfile.Hours(OpeningHours.dayOf(day.day()), day.opens(), day.closes())).toList();
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("INVALID_STATION", "hours: days are MON to SUN");
            }
            return new StationProfile(name, description, types, phone, whatsapp, address, city, latitude, longitude, logoUrl,
                    coverUrl, photos, services == null ? List.of() : services.stream().map(service ->
                            new StationProfile.Service(service.key(), service.name(), service.description(), service.price(),
                                    service.minutes())).toList(),
                    chargers == null ? List.of() : chargers.stream().map(charger ->
                            new StationProfile.ChargerSpec(charger.connector(), charger.powerKw(), charger.howMany())).toList(),
                    days, bays, bookingsOpen, slotMinutes);
        }
    }

    public record OfferRequest(String title, String description, String priceLabel, String imageUrl,
                               @NotNull LocalDate startsOn, @NotNull LocalDate endsOn) {
        Offer.Details toDetails() {
            return new Offer.Details(title, description, priceLabel, imageUrl, startsOn, endsOn);
        }
    }

    public record UploadRequest(@NotBlank String contentType, long sizeBytes) {
    }

    private final StationService stations;
    private final OfferService offers;
    private final StationMediaService media;
    private final StationSearch search;
    private final Clock clock;

    public StationController(StationService stations, OfferService offers, StationMediaService media, StationSearch search,
                             Clock clock) {
        this.stations = stations;
        this.offers = offers;
        this.media = media;
        this.search = search;
        this.clock = clock;
    }

    // ── Anyone ──

    @GetMapping
    @Operation(summary = "Approved stations near a point (or across the country), filtered and sorted",
            description = "type takes one type or several (type=SERVICE,WASH): stations of any of them.")
    SearchResult search(@RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng,
                        @RequestParam(defaultValue = "25") double radiusKm,
                        @RequestParam(required = false) Set<StationType> type,
                        @RequestParam(required = false) Connector connector,
                        @RequestParam(defaultValue = "false") boolean openNow,
                        @RequestParam(defaultValue = "false") boolean offers,
                        @RequestParam(required = false) String q,
                        @RequestParam(defaultValue = "distance") String sort,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "20") int size) {
        if ((lat == null) != (lng == null)) {
            throw new BadRequestException("INVALID_POINT", "Send both lat and lng, or neither");
        }
        return search.search(new StationSearch.Query(lat, lng, Math.clamp(radiusKm, 1, 300), type == null ? Set.of() : type,
                connector, openNow, offers, q,
                "rating".equalsIgnoreCase(sort) ? StationSearch.Sort.RATING : StationSearch.Sort.DISTANCE,
                Math.max(0, page), Math.clamp(size, 1, 50), clock.instant()));
    }

    @GetMapping("/stats")
    @Operation(summary = "Approved stations in numbers: charging (chargers, connectors, power) and service or wash")
    StationStats stats() {
        return search.stats(clock.instant());
    }

    @GetMapping("/{slug}")
    @Operation(summary = "A station's page", description = "Before approval, only its owner and staff see it.")
    StationDetail detail(@PathVariable String slug, Optional<AuthenticatedUser> viewer) {
        return stations.detail(slug, viewer.orElse(null));
    }

    // ── Owners ──

    @PostMapping
    @Operation(summary = "List a station", description = "It shows on the map once an admin approves it.")
    ResponseEntity<OwnedStation> create(AuthenticatedUser owner, @Valid @RequestBody ProfileRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stations.create(owner, body.toProfile()));
    }

    @GetMapping("/mine")
    List<StationSummary> mine(AuthenticatedUser owner) {
        return stations.mine(owner);
    }

    @GetMapping("/{id}/manage")
    OwnedStation manage(AuthenticatedUser owner, @PathVariable UUID id) {
        return stations.manage(owner, id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit a station", description = "Send the version you started from; a newer one is a 409.")
    OwnedStation update(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody ProfileRequest body) {
        if (body.version() == null) {
            throw new BadRequestException("VERSION_REQUIRED", "Send the station's version with the edit");
        }
        return stations.update(owner, id, body.version(), body.toProfile());
    }

    @PostMapping("/{id}/resubmit")
    @Operation(summary = "Send a turned-down station for review again")
    OwnedStation resubmit(AuthenticatedUser owner, @PathVariable UUID id) {
        return stations.resubmit(owner, id);
    }

    @PostMapping("/media")
    @Operation(summary = "Upload a station photo", description = "PUT the file to uploadUrl, then use publicUrl.")
    UploadTicket upload(AuthenticatedUser owner, @Valid @RequestBody UploadRequest body) {
        return media.requestUpload(owner, body.contentType(), body.sizeBytes());
    }

    @GetMapping("/{id}/offers")
    List<OfferView> offers(AuthenticatedUser owner, @PathVariable UUID id) {
        return offers.list(owner, id);
    }

    @PostMapping("/{id}/offers")
    ResponseEntity<OfferView> createOffer(AuthenticatedUser owner, @PathVariable UUID id, @Valid @RequestBody OfferRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(offers.create(owner, id, body.toDetails()));
    }

    @PutMapping("/{id}/offers/{offerId}")
    OfferView updateOffer(AuthenticatedUser owner, @PathVariable UUID id, @PathVariable UUID offerId,
                          @Valid @RequestBody OfferRequest body) {
        return offers.update(owner, id, offerId, body.toDetails());
    }

    @DeleteMapping("/{id}/offers/{offerId}")
    ResponseEntity<Void> deleteOffer(AuthenticatedUser owner, @PathVariable UUID id, @PathVariable UUID offerId) {
        offers.delete(owner, id, offerId);
        return ResponseEntity.noContent().build();
    }
}
