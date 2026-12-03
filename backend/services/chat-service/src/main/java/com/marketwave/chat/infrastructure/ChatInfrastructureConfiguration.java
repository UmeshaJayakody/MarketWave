package com.marketwave.chat.infrastructure;

import com.marketwave.chat.application.ChatProperties;
import com.marketwave.chat.application.port.AdCatalog;
import com.marketwave.chat.application.port.RentalCatalog;
import com.marketwave.chat.infrastructure.listing.ListingAdCatalog;
import com.marketwave.chat.infrastructure.rental.RentalServiceCatalog;
import com.marketwave.chat.infrastructure.realtime.RedisRealtimeChannel;
import com.marketwave.commons.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ChatProperties.class)
public class ChatInfrastructureConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    NewTopic chatEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                             @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.CHAT_EVENTS).partitions(partitions).replicas(replicas).build();
    }

    // ── realtime fan-out between hub instances ──────────────────────────────────────────

    @Bean
    RedisRealtimeChannel realtimeChannel(StringRedisTemplate redis, SimpMessagingTemplate messaging,
                                         SimpUserRegistry users, JsonMapper json) {
        return new RedisRealtimeChannel(redis, messaging, users, json);
    }

    @Bean
    RedisMessageListenerContainer realtimeListener(RedisConnectionFactory connections, RedisRealtimeChannel channel) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connections);
        container.addMessageListener(channel, new ChannelTopic(RedisRealtimeChannel.CHANNEL));
        return container;
    }

    // ── listing-service client ──────────────────────────────────────────────────────────

    /**
     * Resolves {@code http://listing-service} through Eureka. Not a default candidate, so it
     * does not replace Boot's plain RestClient.Builder (which the Eureka client itself uses).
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
    ListingAdCatalog.ListingAdsApi listingAdsApi(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                                                 @Value("${marketwave.clients.listing-url:http://listing-service}") String baseUrl) {
        RestClient client = builder.clone().baseUrl(baseUrl).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build()
                .createClient(ListingAdCatalog.ListingAdsApi.class);
    }

    @Bean
    AdCatalog adCatalog(ListingAdCatalog.ListingAdsApi api, CircuitBreakerFactory<?, ?> circuitBreakers) {
        return new ListingAdCatalog(api, circuitBreakers);
    }

    // ── rental-service client ───────────────────────────────────────────────────────────

    @Bean
    RentalServiceCatalog.RentalVehiclesApi rentalVehiclesApi(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                                                             @Value("${marketwave.clients.rental-url:http://rental-service}") String baseUrl) {
        RestClient client = builder.clone().baseUrl(baseUrl).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build()
                .createClient(RentalServiceCatalog.RentalVehiclesApi.class);
    }

    @Bean
    RentalServiceCatalog.TripBusesApi tripBusesApi(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                                                   @Value("${marketwave.clients.rental-url:http://rental-service}") String baseUrl) {
        RestClient client = builder.clone().baseUrl(baseUrl).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build()
                .createClient(RentalServiceCatalog.TripBusesApi.class);
    }

    @Bean
    RentalCatalog rentalCatalog(RentalServiceCatalog.RentalVehiclesApi api, RentalServiceCatalog.TripBusesApi buses,
                                CircuitBreakerFactory<?, ?> circuitBreakers) {
        return new RentalServiceCatalog(api, buses, circuitBreakers);
    }
}
