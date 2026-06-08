package com.marketwave.listing.infrastructure.identity;

import com.marketwave.listing.application.port.SellerDirectory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Seller details from identity-service over HTTP, the one synchronous call on the ad page.
 * <ul>
 *   <li>Declarative HTTP interface on a {@code @LoadBalanced} RestClient: {@code identity-service}
 *       resolves through Eureka, Spring Cloud LoadBalancer picks an instance.</li>
 *   <li>Circuit breaker "identity": when identity-service is down or slow, calls fail fast
 *       and the ad page renders without the seller card instead of timing out.</li>
 *   <li>Cached for 10 minutes; failures are not cached, so the card returns as soon as
 *       identity-service is back.</li>
 * </ul>
 */
public class IdentitySellerDirectory implements SellerDirectory {

    @HttpExchange("/api/v1/users")
    public interface IdentityUsersApi {

        record PublicProfile(UUID id, String displayName, String avatarUrl, String country, String city,
                             Instant memberSince, boolean emailVerified, boolean seller) {
        }

        @GetExchange("/{userId}/public-profile")
        PublicProfile publicProfile(@PathVariable UUID userId);
    }

    private final IdentityUsersApi api;
    private final CircuitBreaker circuitBreaker;

    public IdentitySellerDirectory(IdentityUsersApi api, CircuitBreakerFactory<?, ?> circuitBreakers) {
        this.api = api;
        this.circuitBreaker = circuitBreakers.create("identity");
    }

    @Override
    @Cacheable(cacheNames = "seller-profiles", unless = "#result == null")
    public Optional<SellerSummary> find(UUID sellerId) {
        return circuitBreaker.run(() -> lookup(sellerId), failure -> Optional.empty());
    }

    private Optional<SellerSummary> lookup(UUID sellerId) {
        try {
            var profile = api.publicProfile(sellerId);
            return Optional.of(new SellerSummary(profile.id(), profile.displayName(), profile.avatarUrl(),
                    profile.city(), profile.memberSince(), profile.emailVerified()));
        } catch (HttpClientErrorException.NotFound e) {
            // A deleted or suspended seller is a normal answer, not a failure for the breaker.
            return Optional.empty();
        }
    }
}
