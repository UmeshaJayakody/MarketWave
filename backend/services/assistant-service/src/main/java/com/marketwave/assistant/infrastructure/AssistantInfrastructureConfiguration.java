package com.marketwave.assistant.infrastructure;

import com.marketwave.assistant.application.AssistantProperties;
import com.marketwave.assistant.infrastructure.clients.MarketplaceApis;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.time.Clock;
import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantInfrastructureConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Resolves {@code http://search-service} and the rest through Eureka. Not a default
     * candidate, so it doesn't replace Boot's plain RestClient.Builder (which Eureka itself uses).
     * Short timeouts: a lookup the model waits on must answer quickly or not at all.
     */
    @Bean(defaultCandidate = false)
    @LoadBalanced
    RestClient.Builder loadBalancedRestClientBuilder() {
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(1));
        timeouts.setReadTimeout(Duration.ofSeconds(4));
        return RestClient.builder().requestFactory(timeouts);
    }

    @Bean
    MarketplaceApis.SearchApi searchApi(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                                        @Value("${marketwave.clients.search-url:http://search-service}") String url) {
        return client(builder, url, MarketplaceApis.SearchApi.class);
    }

    @Bean
    MarketplaceApis.ListingApi listingApi(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                                          @Value("${marketwave.clients.listing-url:http://listing-service}") String url) {
        return client(builder, url, MarketplaceApis.ListingApi.class);
    }

    @Bean
    MarketplaceApis.SiteApi siteApi(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                                    @Value("${marketwave.clients.site-url:http://site-service}") String url) {
        return client(builder, url, MarketplaceApis.SiteApi.class);
    }

    @Bean
    MarketplaceApis.StationApi stationApi(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                                          @Value("${marketwave.clients.station-url:http://station-service}") String url) {
        return client(builder, url, MarketplaceApis.StationApi.class);
    }

    @Bean
    MarketplaceApis.RentalApi rentalApi(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                                        @Value("${marketwave.clients.rental-url:http://rental-service}") String url) {
        return client(builder, url, MarketplaceApis.RentalApi.class);
    }

    @Bean
    MarketplaceApis.CommerceApi commerceApi(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                                            @Value("${marketwave.clients.commerce-url:http://commerce-service}") String url) {
        return client(builder, url, MarketplaceApis.CommerceApi.class);
    }

    private static <T> T client(RestClient.Builder builder, String url, Class<T> api) {
        RestClient client = builder.clone().baseUrl(url).build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build().createClient(api);
    }
}
