package com.marketwave.gateway.routing;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.gateway.filter.factory.RetryGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.GatewayFilterSpec;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.time.Duration;

/**
 * Routes are built from {@link ServiceRoute}. Each HTTP route gets:
 * <ul>
 *   <li><b>rate limiting</b> (Redis token bucket, per user or per IP), stricter for auth;</li>
 *   <li><b>retry</b> for GET only: retrying a POST could create a duplicate order or payment
 *       (non-idempotent), so writes are never retried here;</li>
 *   <li><b>circuit breaker</b> (Resilience4j): when a service keeps failing, calls fail fast
 *       to a 503 fallback instead of piling up threads and timeouts at the edge.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class RouteConfiguration {

    @Bean
    RouteLocator marketWaveRoutes(RouteLocatorBuilder builder,
                                  KeyResolver userOrIpKeyResolver,
                                  @Qualifier("defaultRateLimiter") RedisRateLimiter defaultRateLimiter,
                                  @Qualifier("authRateLimiter") RedisRateLimiter authRateLimiter) {
        RouteLocatorBuilder.Builder routes = builder.routes();

        for (ServiceRoute service : ServiceRoute.values()) {
            String id = service.serviceId();
            RedisRateLimiter limiter = service.isAuthSensitive() ? authRateLimiter : defaultRateLimiter;

            routes.route(id, r -> r.path(service.paths().toArray(String[]::new))
                    .filters(f -> resilient(f, id)
                            .requestRateLimiter(c -> c.setRateLimiter(limiter).setKeyResolver(userOrIpKeyResolver)))
                    .uri("lb://" + id));

            // Each service's OpenAPI document, aggregated into one Swagger UI at the gateway.
            routes.route(id + "-docs", r -> r.path("/docs/" + id + "/v3/api-docs")
                    .filters(f -> f.setPath("/v3/api-docs"))
                    .uri("lb://" + id));
        }

        // STOMP over WebSocket for chat, live bids and notification badges. Long-lived
        // connections: no circuit breaker or retry.
        routes.route("chat-websocket", r -> r.path("/ws/**").uri("lb:ws://chat-service"));

        return routes.build();
    }

    private static GatewayFilterSpec resilient(GatewayFilterSpec filters, String serviceId) {
        return filters
                .retry(retry -> retry
                        .setRetries(2)
                        .setMethods(HttpMethod.GET)
                        .setStatuses(HttpStatus.BAD_GATEWAY, HttpStatus.SERVICE_UNAVAILABLE)
                        .setBackoff(new RetryGatewayFilterFactory.BackoffConfig(
                                Duration.ofMillis(100), Duration.ofSeconds(1), 2, true)))
                .circuitBreaker(cb -> cb
                        .setName(serviceId)
                        .setFallbackUri("forward:/fallback/" + serviceId));
    }
}
