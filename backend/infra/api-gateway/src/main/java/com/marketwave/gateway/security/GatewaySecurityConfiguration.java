package com.marketwave.gateway.security;

import com.marketwave.gateway.GatewayProperties;
import com.marketwave.gateway.web.ClientAddress;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;

/**
 * Edge security. The gateway does <em>authentication</em> only: a request that carries a
 * bearer token must carry a valid, unexpired one (checked against identity-service's
 * JWKS), so forged or expired tokens are rejected before they reach any service. Whether
 * that user may do the thing is decided by the owning service (<em>authorization</em>),
 * so access rules live next to the data instead of being duplicated here.
 * <p>
 * The gateway's own actuator is the exception: health and info for anyone (load balancers,
 * uptime checks; health shows no details), everything else (metrics) only for requests from
 * MarketWave's own network, judged by the visitor's address as worked out through the trusted
 * proxies (ADR 0029). Prometheus scraping from inside gets in; the same request from the
 * internet, through the TLS proxy, doesn't.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
public class GatewaySecurityConfiguration {

    @Bean
    SecurityWebFilterChain gatewaySecurityFilterChain(ServerHttpSecurity http, GatewayProperties properties) {
        ClientAddress clientAddress = new ClientAddress(properties.trustedProxies());
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .pathMatchers("/actuator/**").access((authentication, context) ->
                                Mono.just(new AuthorizationDecision(fromInside(clientAddress, context.getExchange()))))
                        .anyExchange().permitAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .build();
    }

    /** The visitor's address, worked out as for the rate limit, is one of MarketWave's own. */
    static boolean fromInside(ClientAddress clientAddress, ServerWebExchange exchange) {
        InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
        String peer = remote == null || remote.getAddress() == null ? "unknown" : remote.getAddress().getHostAddress();
        String visitor = clientAddress.resolve(peer, exchange.getRequest().getHeaders().getOrEmpty("X-Forwarded-For"));
        return clientAddress.isTrusted(visitor);
    }

    /**
     * The marketplace and every dealer site ({@code *.root-domain}) call the API from the
     * browser, with credentials so the httpOnly refresh-token cookie is sent.
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(GatewayProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOriginPatterns(properties.allowedOriginPatterns());
        cors.setAllowedMethods(List.of(
                HttpMethod.GET.name(), HttpMethod.POST.name(), HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(), HttpMethod.DELETE.name(), HttpMethod.OPTIONS.name()));
        cors.setAllowedHeaders(List.of("*"));
        cors.setExposedHeaders(List.of("X-Correlation-Id", "ETag", "Location", "Retry-After"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
