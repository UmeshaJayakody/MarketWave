package com.marketwave.listing.domain.moderation;

import java.math.BigDecimal;

/**
 * What the checks look at: the ad's text and numbers plus facts the application layer
 * gathered (how many ads this seller already had approved, whether a near-duplicate exists),
 * so the checks themselves stay pure and easy to test.
 */
public record ModerationSubject(
        String title,
        String description,
        int categoryId,
        int manufactureYear,
        BigDecimal price,
        String currency,
        long approvedAdsBySeller,
        boolean similarAdExists) {
}
