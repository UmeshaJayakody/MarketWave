package com.marketwave.notification.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Map;

/** Prices as people read them in notifications: "Rs 6,750,000", "AED 85,000". */
final class Money {

    private static final Map<String, String> SYMBOLS = Map.of("LKR", "Rs", "INR", "₹", "GBP", "£", "USD", "$");

    private Money() {
    }

    static String format(BigDecimal amount, String currency) {
        if (amount == null) {
            return null;
        }
        DecimalFormat grouping = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.ENGLISH));
        String number = grouping.format(amount.setScale(0, RoundingMode.HALF_UP));
        String code = currency == null ? "" : currency;
        String symbol = SYMBOLS.getOrDefault(code, code);
        return symbol.length() == 1 ? symbol + number : (symbol + " " + number).strip();
    }
}
