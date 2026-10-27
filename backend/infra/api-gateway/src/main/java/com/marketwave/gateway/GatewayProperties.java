package com.marketwave.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * {@code marketwave.gateway.*}
 *
 * @param allowedOriginPatterns browser origins allowed to call the API, e.g.
 *                              {@code https://marketwave.lk} and {@code https://*.marketwave.lk}
 */
@ConfigurationProperties("marketwave.gateway")
public record GatewayProperties(List<String> allowedOriginPatterns) {

    public GatewayProperties {
        allowedOriginPatterns = allowedOriginPatterns == null || allowedOriginPatterns.isEmpty()
                ? List.of("http://localhost:3000", "http://*.localhost:3000")
                : List.copyOf(allowedOriginPatterns);
    }
}
