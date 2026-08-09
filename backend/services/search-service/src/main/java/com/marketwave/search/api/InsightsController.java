package com.marketwave.search.api;

import com.marketwave.search.application.PriceInsights;
import com.marketwave.search.application.PriceInsights.AdPriceInsight;
import com.marketwave.search.application.PriceInsights.PriceEstimate;
import com.marketwave.search.application.PriceInsights.PriceQuestion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.UUID;

/** Prices from the market: estimates for My Garage, and how an ad's asking price compares. */
@RestController
@RequestMapping("/api/v1/insights")
@Tag(name = "Price insights")
public class InsightsController {

    private static final CacheControl SHORT = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private final PriceInsights insights;

    public InsightsController(PriceInsights insights) {
        this.insights = insights;
    }

    @GetMapping("/price")
    @Operation(summary = "Estimate a vehicle's price from comparable live ads",
            description = "brand and model (or body) are slugs, fuel an enum name. 204 when there are too few comparables.")
    ResponseEntity<PriceEstimate> price(@RequestParam(required = false) String country, @RequestParam String brand,
                                        @RequestParam(required = false) String model,
                                        @RequestParam(required = false) String body, @RequestParam int year,
                                        @RequestParam(required = false) Integer mileageKm,
                                        @RequestParam(required = false) String fuel) {
        return insights.estimate(new PriceQuestion(country, brand, model, body, year, mileageKm, fuel))
                .map(estimate -> ResponseEntity.ok().cacheControl(SHORT).body(estimate))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/ads/{adId}")
    @Operation(summary = "How an ad's asking price compares with similar ads; 204 when there is no sure answer")
    ResponseEntity<AdPriceInsight> ad(@PathVariable UUID adId) {
        return insights.forAd(adId)
                .map(insight -> ResponseEntity.ok().cacheControl(SHORT).body(insight))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
