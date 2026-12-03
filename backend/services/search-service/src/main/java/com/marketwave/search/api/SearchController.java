package com.marketwave.search.api;

import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.search.application.QueryUnderstanding;
import com.marketwave.search.application.SearchQueries;
import com.marketwave.search.application.SearchViews.CityView;
import com.marketwave.search.application.SearchViews.SearchResult;
import com.marketwave.search.application.SearchViews.SearchStats;
import com.marketwave.search.application.SearchViews.Suggestions;
import com.marketwave.search.application.SearchViews.UnderstandView;
import com.marketwave.search.domain.Facets;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Public search. Filters are the /vehicles page's own URL parameters, passed through as is:
 * q, country, category, brand, model, body (slugs); fuel, transmission, condition (either
 * {@code plugin-hybrid} or {@code PLUGIN_HYBRID}); yearMin/yearMax, priceMin/priceMax,
 * mileageMax; city; near (a city slug) or lat+lng, with radiusKm; storeId.
 */
@RestController
@RequestMapping("/api/v1/search")
@Tag(name = "Search")
public class SearchController {

    private static final CacheControl SHORT = CacheControl.maxAge(Duration.ofSeconds(30)).cachePublic();
    private static final CacheControl LONG = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();

    private final SearchQueries queries;
    private final QueryUnderstanding understanding;

    public SearchController(SearchQueries queries, QueryUnderstanding understanding) {
        this.queries = queries;
        this.understanding = understanding;
    }

    @GetMapping("/ads")
    @Operation(summary = "Search live ads",
            description = "Keyset-paginated: pass nextCursor back as cursor. Sort: relevance (default with q), newest "
                          + "(default otherwise), price-low, price-high, year-newest, mileage-low, nearest. When "
                          + "keywords match nothing exactly, results are close spellings and match is FUZZY; send "
                          + "match=fuzzy with the cursor for further pages.")
    SearchResult search(@Parameter(hidden = true) @RequestParam Map<String, String> params,
                        @RequestParam(required = false) String cursor,
                        @RequestParam(defaultValue = "" + SearchQueries.DEFAULT_LIMIT) int limit) {
        return queries.search(params, cursor, limit);
    }

    @GetMapping("/understand")
    @Operation(summary = "Read a typed sentence as filters",
            description = "\"family SUV under 8 million near Kandy\" becomes body=suv, priceMax=8000000, near=kandy, "
                          + "radiusKm=25 and the keyword \"family\". Rules always run; a configured language model may "
                          + "add what they missed (not with rules=true). queryString applies the result on /vehicles.")
    UnderstandView understand(@RequestParam String q, @RequestParam(required = false) String country,
                              @RequestParam(defaultValue = "false") boolean rules) {
        return understanding.understand(q, country, rules);
    }

    @GetMapping("/facets")
    @Operation(summary = "Counts per filter value for a search",
            description = "Same parameters as /ads. Each facet is counted with every other filter applied but not its own.")
    ResponseEntity<Facets> facets(@Parameter(hidden = true) @RequestParam Map<String, String> params) {
        return ResponseEntity.ok().cacheControl(SHORT).body(queries.facets(params));
    }

    @GetMapping("/suggest")
    @Operation(summary = "Makes and models for a search box as the user types")
    ResponseEntity<Suggestions> suggest(@RequestParam String q, @RequestParam(required = false) String country) {
        return ResponseEntity.ok().cacheControl(SHORT).body(queries.suggest(q, country));
    }

    @GetMapping("/stats")
    @Operation(summary = "Live ads in total, per category and for the busiest makes")
    ResponseEntity<SearchStats> stats(@RequestParam(required = false) String country) {
        return ResponseEntity.ok().cacheControl(SHORT).body(queries.stats(country));
    }

    @GetMapping("/cities")
    @Operation(summary = "Places for the location picker")
    ResponseEntity<List<CityView>> cities(@RequestParam(defaultValue = "") String q,
                                          @RequestParam(required = false) String country) {
        return ResponseEntity.ok().cacheControl(LONG).body(queries.cities(q, country));
    }

    @GetMapping("/cities/nearest")
    @Operation(summary = "The city closest to a point (within 100 km), to name the visitor's location")
    CityView nearestCity(@RequestParam double lat, @RequestParam double lng) {
        return queries.nearestCity(lat, lng).orElseThrow(() -> new NotFoundException("City near", lat + "," + lng));
    }
}
