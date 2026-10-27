package com.marketwave.listing.infrastructure;

import com.marketwave.commons.events.Topics;
import com.marketwave.listing.application.MediaProperties;
import com.marketwave.listing.application.port.ImageResizer;
import com.marketwave.listing.application.port.MediaStorage;
import com.marketwave.listing.application.port.SellerDirectory;
import com.marketwave.listing.application.port.ViewCounter;
import com.marketwave.listing.domain.moderation.ModerationPipeline;
import com.marketwave.listing.infrastructure.identity.IdentitySellerDirectory;
import com.marketwave.listing.infrastructure.images.ThumbnailatorImageResizer;
import com.marketwave.listing.infrastructure.redis.RedisViewCounter;
import com.marketwave.listing.infrastructure.storage.InMemoryMediaStorage;
import com.marketwave.listing.infrastructure.storage.S3MediaStorage;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import com.marketwave.listing.application.port.PriceEstimator;
import com.marketwave.listing.infrastructure.search.SearchPriceEstimator;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

@Configuration(proxyBeanMethods = false)
public class ListingInfrastructureConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    ModerationPipeline moderationPipeline() {
        return ModerationPipeline.standard();
    }

    @Bean
    NewTopic listingEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                                @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.LISTING_EVENTS).partitions(partitions).replicas(replicas).build();
    }

    // ── Media storage (strategy chosen by configuration) ────────────────────────────────

    @Bean
    @ConditionalOnProperty(name = "marketwave.media.storage", havingValue = "s3", matchIfMissing = true)
    MediaStorage s3MediaStorage(MediaProperties properties,
                                @Value("${marketwave.media.cors-allowed-origins:http://localhost:3000,http://*.localhost:3000}")
                                List<String> allowedOrigins) {
        S3MediaStorage storage = new S3MediaStorage(properties);
        if (properties.createBucket()) {
            storage.prepareBucket(allowedOrigins);
        }
        return storage;
    }

    @Bean
    @ConditionalOnProperty(name = "marketwave.media.storage", havingValue = "memory")
    MediaStorage inMemoryMediaStorage() {
        return new InMemoryMediaStorage();
    }

    @Bean
    ImageResizer imageResizer() {
        return new ThumbnailatorImageResizer();
    }

    @Bean
    ViewCounter viewCounter(StringRedisTemplate redis) {
        return new RedisViewCounter(redis);
    }

    // ── identity-service client ─────────────────────────────────────────────────────────

    /**
     * Resolves {@code http://identity-service} through Eureka (client-side load balancing).
     * Not a default candidate: it must not replace Boot's plain RestClient.Builder, which other
     * clients (the Eureka client itself) use to reach real hosts like localhost:8761.
     */
    @Bean(defaultCandidate = false)
    @LoadBalanced
    RestClient.Builder loadBalancedRestClientBuilder() {
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(1));
        timeouts.setReadTimeout(Duration.ofSeconds(2));
        return RestClient.builder().requestFactory(timeouts);
    }

    @Bean
    IdentitySellerDirectory.IdentityUsersApi identityUsersApi(
            @Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
            @Value("${marketwave.clients.identity-url:http://identity-service}") String baseUrl) {
        RestClient client = builder.clone().baseUrl(baseUrl).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build()
                .createClient(IdentitySellerDirectory.IdentityUsersApi.class);
    }

    @Bean
    SellerDirectory sellerDirectory(IdentitySellerDirectory.IdentityUsersApi api, CircuitBreakerFactory<?, ?> circuitBreakers) {
        return new IdentitySellerDirectory(api, circuitBreakers);
    }

    // ── search-service client (price estimates for My Garage) ───────────────────────────

    @Bean
    SearchPriceEstimator.SearchInsightsApi searchInsightsApi(
            @Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
            @Value("${marketwave.clients.search-url:http://search-service}") String baseUrl) {
        RestClient client = builder.clone().baseUrl(baseUrl).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build()
                .createClient(SearchPriceEstimator.SearchInsightsApi.class);
    }

    @Bean
    PriceEstimator priceEstimator(SearchPriceEstimator.SearchInsightsApi api, CircuitBreakerFactory<?, ?> circuitBreakers) {
        return new SearchPriceEstimator(api, circuitBreakers);
    }
}
