package com.marketwave.chat.infrastructure.listing;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.marketwave.chat.application.port.AdCatalog;
import com.marketwave.commons.core.error.DependencyUnavailableException;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The ad a buyer is asking about, from listing-service's public ad endpoint (anonymous, so
 * only public ads are found). Called once per new conversation, never per message.
 * <ul>
 *   <li>HTTP interface on a {@code @LoadBalanced} RestClient: {@code listing-service} resolves
 *       through Eureka.</li>
 *   <li>Circuit breaker "listing": while listing-service is failing, new conversations fail
 *       fast with 503 instead of tying up threads. Existing conversations never call it.</li>
 * </ul>
 */
public class ListingAdCatalog implements AdCatalog {

    @HttpExchange("/api/v1/ads")
    public interface ListingAdsApi {

        @JsonIgnoreProperties(ignoreUnknown = true)
        record PublicAd(UUID id, String slug, String status, String title, BigDecimal price, String currency,
                        UUID ownerId, UUID storeId, Store store, Seller seller, List<Photo> photos) {
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        record Store(String name) {
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        record Seller(String displayName) {
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        record Photo(String thumbUrl, String mediumUrl) {
        }

        @GetExchange("/{adId}")
        PublicAd ad(@PathVariable UUID adId);
    }

    private final ListingAdsApi api;
    private final CircuitBreaker circuitBreaker;

    public ListingAdCatalog(ListingAdsApi api, CircuitBreakerFactory<?, ?> circuitBreakers) {
        this.api = api;
        this.circuitBreaker = circuitBreakers.create("listing");
    }

    @Override
    public Optional<ChatableAd> find(UUID adId) {
        return circuitBreaker.run(() -> lookup(adId), failure -> {
            throw new DependencyUnavailableException("LISTING_UNAVAILABLE",
                    "Messaging is unavailable for a moment. Please try again shortly.");
        });
    }

    private Optional<ChatableAd> lookup(UUID adId) {
        try {
            ListingAdsApi.PublicAd ad = api.ad(adId);
            String sellerName = ad.store() != null ? ad.store().name() : ad.seller() != null ? ad.seller().displayName() : null;
            String image = ad.photos() == null ? null : ad.photos().stream()
                    .map(photo -> photo.thumbUrl() != null ? photo.thumbUrl() : photo.mediumUrl())
                    .filter(Objects::nonNull)
                    .findFirst().orElse(null);
            return Optional.of(new ChatableAd(ad.id(), ad.slug(), ad.status(), ad.title(), ad.ownerId(), ad.storeId(),
                    sellerName, image, ad.price(), ad.currency()));
        } catch (HttpClientErrorException.NotFound e) {
            // No such public ad: a normal answer, not a failure for the breaker.
            return Optional.empty();
        }
    }
}
