package com.marketwave.listing.domain.moderation;

import java.math.BigDecimal;

/**
 * What the checks look at: the ad's text and numbers plus facts the application layer
 * gathered (how many ads this seller already had approved, whether a near-duplicate exists,
 * what the AI scam check said), so the checks themselves stay pure and easy to test.
 *
 * @param scamSignal the AI scam check's answer, or null when it was not asked or did not answer
 */
public record ModerationSubject(
        String title,
        String description,
        int categoryId,
        int manufactureYear,
        BigDecimal price,
        String currency,
        long approvedAdsBySeller,
        boolean similarAdExists,
        ScamSignal scamSignal) {

    public ModerationSubject(String title, String description, int categoryId, int manufactureYear, BigDecimal price,
                             String currency, long approvedAdsBySeller, boolean similarAdExists) {
        this(title, description, categoryId, manufactureYear, price, currency, approvedAdsBySeller, similarAdExists, null);
    }
}
