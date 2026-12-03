package com.marketwave.assistant.infrastructure.clients;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.UUID;

/**
 * The other services' public and account endpoints the assistant reads, through Eureka. Answers
 * are read as JSON trees: the assistant uses a few fields of each and shouldn't break when a
 * service adds more. Account calls carry the visitor's own token, so each service decides
 * what is theirs.
 */
public final class MarketplaceApis {

    private MarketplaceApis() {
    }

    @HttpExchange("/api/v1")
    public interface SearchApi {

        @GetExchange("/search/ads")
        JsonNode ads(@RequestParam Map<String, String> filters);

        /** The search's reading of a sentence; {@code rules}: the rules alone, never the model (instant). */
        @GetExchange("/search/understand")
        JsonNode understand(@RequestParam("q") String sentence, @RequestParam("rules") boolean rules);

        @GetExchange("/search/cities")
        JsonNode cities(@RequestParam("q") String name);

        @GetExchange("/insights/ads/{adId}")
        ResponseEntity<JsonNode> adPrice(@PathVariable UUID adId);

        @GetExchange("/insights/price")
        ResponseEntity<JsonNode> estimate(@RequestParam Map<String, String> question);

        @GetExchange("/compare/{left}/{right}")
        JsonNode compare(@PathVariable String left, @PathVariable String right);
    }

    @HttpExchange("/api/v1")
    public interface ListingApi {

        @GetExchange("/ads/{slug}")
        JsonNode ad(@PathVariable String slug);

        @GetExchange("/ads/liked")
        JsonNode liked(@RequestHeader("Authorization") String bearer, @RequestParam("limit") int limit);

        @GetExchange("/ads/mine")
        JsonNode mine(@RequestHeader("Authorization") String bearer, @RequestParam("limit") int limit);
    }

    @HttpExchange("/api/v1")
    public interface SiteApi {

        @GetExchange("/stores")
        JsonNode stores(@RequestParam Map<String, String> filters);

        @GetExchange("/blog/guides")
        JsonNode guides(@RequestParam("page") int page, @RequestParam("size") int size);

        @GetExchange("/blog/guides/{slug}")
        JsonNode guide(@PathVariable String slug);
    }

    @HttpExchange("/api/v1")
    public interface StationApi {

        @GetExchange("/stations")
        JsonNode stations(@RequestParam Map<String, String> filters);

        @GetExchange("/stations/bookings/mine")
        JsonNode myBookings(@RequestHeader("Authorization") String bearer);
    }

    @HttpExchange("/api/v1/rentals")
    public interface RentalApi {

        @GetExchange("/vehicles")
        JsonNode vehicles(@RequestParam Map<String, String> filters);

        @GetExchange("/trip-buses")
        JsonNode buses(@RequestParam Map<String, String> filters);

        @GetExchange("/bookings/mine")
        JsonNode myBookings(@RequestHeader("Authorization") String bearer);

        @GetExchange("/trips")
        JsonNode myTrips(@RequestHeader("Authorization") String bearer);
    }

    @HttpExchange("/api/v1")
    public interface CommerceApi {

        @GetExchange("/preorders/mine")
        JsonNode myPreorders(@RequestHeader("Authorization") String bearer);
    }
}
