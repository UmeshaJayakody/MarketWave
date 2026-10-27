package com.marketwave.listing.infrastructure.search;

import com.marketwave.listing.application.port.PriceEstimator;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.math.BigDecimal;

/**
 * Price estimates from search-service, through the same kind of client as seller details: an
 * HTTP interface on a {@code @LoadBalanced} RestClient ({@code http://search-service} through
 * Eureka) behind the circuit breaker "search". When search-service is down or slow the garage
 * still loads, with the estimates marked unavailable, and stops waiting on it until it is back.
 */
public class SearchPriceEstimator implements PriceEstimator {

    @HttpExchange("/api/v1/insights")
    public interface SearchInsightsApi {

        record PriceEstimate(BigDecimal estimate, BigDecimal low, BigDecimal high, String currency, int comparables,
                             String basis, String confidence) {
        }

        /** 204 when there are too few comparable ads. */
        @GetExchange("/price")
        ResponseEntity<PriceEstimate> price(@RequestParam String country, @RequestParam String brand,
                                            @RequestParam String model, @RequestParam int year,
                                            @RequestParam(required = false) Integer mileageKm,
                                            @RequestParam(required = false) String fuel);
    }

    private final SearchInsightsApi api;
    private final CircuitBreaker circuitBreaker;

    public SearchPriceEstimator(SearchInsightsApi api, CircuitBreakerFactory<?, ?> circuitBreakers) {
        this.api = api;
        this.circuitBreaker = circuitBreakers.create("search");
    }

    @Override
    public EstimateResult estimate(PriceQuestion question) {
        return circuitBreaker.run(() -> {
            ResponseEntity<SearchInsightsApi.PriceEstimate> response = api.price(question.country(), question.brand(),
                    question.model(), question.year(), question.mileageKm(), question.fuelType());
            SearchInsightsApi.PriceEstimate body = response.getBody();
            if (body == null) {
                return new EstimateResult.NotEnoughData();
            }
            return new EstimateResult.Available(new Estimate(body.estimate(), body.low(), body.high(), body.currency(),
                    body.comparables(), body.basis(), body.confidence()));
        }, failure -> new EstimateResult.Unavailable());
    }
}
