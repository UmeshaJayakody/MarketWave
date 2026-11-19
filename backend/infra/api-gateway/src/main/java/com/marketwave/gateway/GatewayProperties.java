package com.marketwave.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * {@code marketwave.gateway.*}
 *
 * @param allowedOriginPatterns browser origins allowed to call the API, e.g.
 *                              {@code https://marketwave.lk} and {@code https://*.marketwave.lk}
 * @param trustedProxies        proxies whose X-Forwarded-For entries are believed (addresses or
 *                              CIDR ranges): MarketWave's own frontend server and TLS proxy, on
 *                              the private network. Visitors' own addresses are public, so the
 *                              default (loopback and private ranges) never trusts a visitor.
 */
@ConfigurationProperties("marketwave.gateway")
public record GatewayProperties(List<String> allowedOriginPatterns, List<String> trustedProxies) {

    public GatewayProperties {
        allowedOriginPatterns = allowedOriginPatterns == null || allowedOriginPatterns.isEmpty()
                ? List.of("http://localhost:3000", "http://*.localhost:3000")
                : List.copyOf(allowedOriginPatterns);
        trustedProxies = trustedProxies == null || trustedProxies.isEmpty()
                ? List.of("127.0.0.0/8", "::1", "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "fc00::/7")
                : List.copyOf(trustedProxies);
    }
}
