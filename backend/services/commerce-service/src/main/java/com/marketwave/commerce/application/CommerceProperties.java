package com.marketwave.commerce.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param gateway      MOCK (a test checkout page in the web app) or PAYHERE
 * @param frontendUrl  where buyers come back to after paying
 * @param publicApiUrl the API as the internet sees it: PayHere posts its notifications there
 */
@ConfigurationProperties("marketwave.commerce")
public record CommerceProperties(String gateway, String frontendUrl, String publicApiUrl, PayHere payhere) {

    public record PayHere(String checkoutUrl, String merchantId, String merchantSecret) {
    }

    public CommerceProperties {
        gateway = gateway == null || gateway.isBlank() ? "MOCK" : gateway.toUpperCase();
        frontendUrl = trim(frontendUrl, "http://localhost:3000");
        publicApiUrl = trim(publicApiUrl, "http://localhost:8080");
        payhere = payhere == null ? new PayHere(null, null, null) : payhere;
    }

    private static String trim(String url, String fallback) {
        return (url == null || url.isBlank() ? fallback : url).replaceAll("/+$", "");
    }
}
