package com.marketwave.gateway.web;

import com.marketwave.gateway.GatewayProperties;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.List;

/**
 * Works out the visitor's address once, at the edge ({@link ClientAddress}), keeps it on the
 * exchange for the rate limiter, and sends it to the services as {@value #HEADER}, replacing
 * any copy the caller sent. Services read it as the request's remote address (commons-web),
 * so sessions, view counts and per-visitor limits all see the same, unforgeable address.
 */
@Component
public class ClientAddressGlobalFilter implements GlobalFilter, Ordered {

    public static final String HEADER = "X-MarketWave-Client";
    public static final String ATTRIBUTE = ClientAddressGlobalFilter.class.getName() + ".address";

    private final ClientAddress clientAddress;

    public ClientAddressGlobalFilter(GatewayProperties properties) {
        this.clientAddress = new ClientAddress(properties.trustedProxies());
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String address = resolve(exchange);
        exchange.getAttributes().put(ATTRIBUTE, address);
        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> headers.set(HEADER, address))
                .build();
        return chain.filter(exchange.mutate().request(request).build());
    }

    private String resolve(ServerWebExchange exchange) {
        InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
        String peer = remote == null || remote.getAddress() == null ? "unknown" : remote.getAddress().getHostAddress();
        List<String> forwardedFor = exchange.getRequest().getHeaders().getOrEmpty("X-Forwarded-For");
        return clientAddress.resolve(peer, forwardedFor);
    }

    /** Right after the correlation ID, before anything (the rate limiter) needs the address. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
