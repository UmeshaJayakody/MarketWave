package com.marketwave.listing.api;

import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.application.AdSearch;
import com.marketwave.listing.application.AdViews.AdCard;
import com.marketwave.listing.application.AdViews.AdDetail;
import com.marketwave.listing.application.EngagementService;
import com.marketwave.listing.application.ListingQueries;
import com.marketwave.listing.domain.FuelType;
import com.marketwave.listing.domain.Transmission;
import com.marketwave.listing.domain.VehicleCondition;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What anyone can see: the feed, the latest ads and individual ad pages. */
@RestController
@RequestMapping("/api/v1/ads")
@Validated
@Tag(name = "Ads (public)")
public class PublicAdsController {

    private final ListingQueries queries;
    private final EngagementService engagement;

    public PublicAdsController(ListingQueries queries, EngagementService engagement) {
        this.queries = queries;
        this.engagement = engagement;
    }

    @GetMapping
    @Operation(summary = "Browse live ads with filters", description = "Keyset-paginated: pass nextCursor back as cursor.")
    CursorPage<AdCard> search(@RequestParam(required = false) String q,
                              @RequestParam(required = false) Integer categoryId,
                              @RequestParam(required = false) Integer brandId,
                              @RequestParam(required = false) Integer modelId,
                              @RequestParam(required = false) Integer bodyTypeId,
                              @RequestParam(required = false) Integer yearMin,
                              @RequestParam(required = false) Integer yearMax,
                              @RequestParam(required = false) BigDecimal priceMin,
                              @RequestParam(required = false) BigDecimal priceMax,
                              @RequestParam(required = false) Integer mileageMax,
                              @RequestParam(required = false) FuelType fuelType,
                              @RequestParam(required = false) Transmission transmission,
                              @RequestParam(required = false) VehicleCondition condition,
                              @RequestParam(required = false) String country,
                              @RequestParam(required = false) String city,
                              @RequestParam(required = false) UUID storeId,
                              @RequestParam(required = false) UUID sellerId,
                              @RequestParam(defaultValue = "NEWEST") AdSearch.SortOrder sort,
                              @RequestParam(required = false) String cursor,
                              @RequestParam(defaultValue = "24") @Min(1) @Max(60) int limit,
                              Optional<AuthenticatedUser> viewer) {
        AdSearch search = new AdSearch(q, categoryId, brandId, modelId, bodyTypeId, yearMin, yearMax, priceMin,
                priceMax, mileageMax, fuelType, transmission, condition, country, city, storeId, sellerId, sort);
        return queries.search(search, cursor, limit, viewer);
    }

    @GetMapping("/latest")
    @Operation(summary = "Newest live ads, e.g. for the home page")
    List<AdCard> latest(@RequestParam(required = false) String country,
                        @RequestParam(defaultValue = "12") @Min(1) @Max(48) int limit,
                        Optional<AuthenticatedUser> viewer) {
        return queries.latest(country, limit, viewer);
    }

    @GetMapping("/{idOrSlug}")
    @Operation(summary = "An ad page, by ID or slug")
    AdDetail detail(@PathVariable String idOrSlug, Optional<AuthenticatedUser> viewer) {
        return queries.detail(idOrSlug, viewer);
    }

    @PostMapping("/{adId}/views")
    @Operation(summary = "Count a page view", description = "Deduplicated per viewer for 30 minutes.")
    ResponseEntity<Void> view(@PathVariable UUID adId, Optional<AuthenticatedUser> viewer, HttpServletRequest request) {
        engagement.recordView(adId, viewer.map(user -> "u:" + user.id()).orElseGet(() -> "a:" + anonymousKey(request)));
        return ResponseEntity.accepted().build();
    }

    /** A pseudonymous key (hash of IP and browser) so anonymous views can be deduplicated without storing IPs. */
    private static String anonymousKey(HttpServletRequest request) {
        String raw = request.getRemoteAddr() + "|" + request.getHeader(HttpHeaders.USER_AGENT);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
