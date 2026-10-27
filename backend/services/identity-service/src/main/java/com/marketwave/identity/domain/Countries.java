package com.marketwave.identity.domain;

import java.util.Map;

/** Countries MarketWave operates in, with the currency new users default to. */
public final class Countries {

    private static final Map<String, String> CURRENCY_BY_COUNTRY = Map.of(
            "LK", "LKR",
            "IN", "INR",
            "AE", "AED",
            "AU", "AUD",
            "GB", "GBP",
            "US", "USD");

    private Countries() {
    }

    public static boolean isSupported(String countryCode) {
        return countryCode != null && CURRENCY_BY_COUNTRY.containsKey(countryCode.toUpperCase());
    }

    public static String defaultCurrency(String countryCode) {
        return CURRENCY_BY_COUNTRY.getOrDefault(countryCode == null ? "" : countryCode.toUpperCase(), "USD");
    }
}
