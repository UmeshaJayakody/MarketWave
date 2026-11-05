package com.marketwave.search.domain.compare;

import com.marketwave.commons.core.error.BadRequestException;

import java.util.Objects;
import java.util.UUID;

/**
 * Two ads compared, in a fixed order (by their IDs as text), so "A vs B" and "B vs A" are the
 * same comparison and share one write-up.
 */
public record Pair(UUID first, UUID second) {

    public Pair {
        Objects.requireNonNull(first);
        Objects.requireNonNull(second);
        if (first.toString().compareTo(second.toString()) >= 0) {
            throw new IllegalArgumentException("A pair's first ad sorts before its second");
        }
    }

    /** @throws BadRequestException SAME_AD when both are one ad */
    public static Pair of(UUID one, UUID other) {
        if (one.equals(other)) {
            throw new BadRequestException("SAME_AD", "Choose two different vehicles to compare");
        }
        return one.toString().compareTo(other.toString()) < 0 ? new Pair(one, other) : new Pair(other, one);
    }

    /** Whether {@code ad} is this pair's first: the page shows it on the left. */
    public boolean startsWith(UUID ad) {
        return first.equals(ad);
    }
}
