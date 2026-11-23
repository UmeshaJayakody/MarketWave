package com.marketwave.gateway.security;

import com.marketwave.gateway.web.ClientAddress;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.InetSocketAddress;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GatewaySecurityConfigurationTest {

    private final ClientAddress clientAddress = new ClientAddress(List.of("127.0.0.0/8", "10.0.0.0/8", "172.16.0.0/12"));

    private boolean fromInside(String peer, String... forwardedFor) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/actuator/prometheus")
                .remoteAddress(new InetSocketAddress(peer, 40000));
        if (forwardedFor.length > 0) {
            request.header("X-Forwarded-For", forwardedFor);
        }
        return GatewaySecurityConfiguration.fromInside(clientAddress, MockServerWebExchange.from(request));
    }

    @Test
    void prometheusOnThePrivateNetworkGetsTheMetrics() {
        assertThat(fromInside("172.18.0.9")).isTrue();
    }

    @Test
    void theInternetDoesntEvenThroughTheTlsProxy() {
        assertThat(fromInside("203.0.113.7")).isFalse();
        assertThat(fromInside("10.0.0.5", "203.0.113.7")).isFalse();
        // Writing a private address into the header doesn't help: the proxy adds the real one on the right.
        assertThat(fromInside("10.0.0.5", "10.0.0.8, 203.0.113.7")).isFalse();
    }
}
