package com.marketwave.gateway.ratelimit;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.security.Principal;

/**
 * Token-bucket rate limiting stored in Redis, so the limit holds across all gateway
 * replicas. The bucket refills at {@code replenishRate} tokens/second up to
 * {@code burstCapacity}; each request costs {@code requestedTokens}.
 * If Redis is unreachable the limiter fails open (requests pass), trading strictness for
 * availability.
 */
@Configuration(proxyBeanMethods = false)
public class RateLimitConfiguration {

    /** Normal API traffic: 20 requests/second sustained, bursts of 40. */
    @Bean
    @Primary
    RedisRateLimiter defaultRateLimiter() {
        return new RedisRateLimiter(20, 40, 1);
    }

    /**
     * Login/register/password reset: each request costs 6 tokens at 1 token/second, so
     * about 10 attempts per minute with a burst of 5 before callers start getting 429s.
     */
    @Bean
    RedisRateLimiter authRateLimiter() {
        return new RedisRateLimiter(1, 30, 6);
    }

    /** Signed-in users are limited per account (sub claim), anonymous callers per IP. */
    @Bean
    KeyResolver userOrIpKeyResolver() {
        return exchange -> exchange.getPrincipal()
                .map(Principal::getName)
                .map(userId -> "user:" + userId)
                .switchIfEmpty(Mono.fromSupplier(() -> {
                    InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
                    return "ip:" + (remote == null ? "unknown" : remote.getAddress().getHostAddress());
                }));
    }
}
