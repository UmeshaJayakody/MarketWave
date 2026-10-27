package com.marketwave.notification.domain;

/**
 * Where a notification's MarketWave link leads on a dealer's website, for that site's customers:
 * their pre-orders and messages live under {@code /account} there, and ads are {@code /vehicles}.
 */
public final class WebsiteLinks {

    private WebsiteLinks() {
    }

    public static String of(String link) {
        if (link == null || link.isBlank()) {
            return "/account";
        }
        if (link.startsWith("/preorders/") || link.equals("/messages") || link.startsWith("/messages/")) {
            return "/account" + link;
        }
        if (link.startsWith("/ads/")) {
            return "/vehicles/" + link.substring("/ads/".length());
        }
        if (link.startsWith("/account/")) {
            return link;
        }
        return "/account";
    }
}
