package com.marketwave.search.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

/**
 * What a vehicle is worth, from what similar ones are listed for. Each comparable's price is
 * first adjusted to the vehicle in question: about {@value #YEARLY_DEPRECIATION_PERCENT}% per
 * year of age, and {@value #PER_10000_KM_PERCENT}% per 10,000 km of mileage, so a 2016 car
 * says something about a 2017 one. The estimate is the median of the adjusted prices, and the
 * likely range their middle half; medians shrug off the odd mispriced ad.
 */
public final class PriceModel {

    public static final int YEARLY_DEPRECIATION_PERCENT = 7;
    public static final double PER_10000_KM_PERCENT = 1.5;
    public static final int MIN_COMPARABLES = 3;
    /** Mileage never moves a price by more than this much either way. */
    private static final double MAX_MILEAGE_ADJUSTMENT = 0.25;

    private PriceModel() {
    }

    /** A listed vehicle like the one being valued. */
    public record Comparable(BigDecimal price, int year, Integer mileageKm) {
    }

    /** The estimate and the range most similar vehicles are listed in, rounded. */
    public record Range(BigDecimal estimate, BigDecimal low, BigDecimal high) {
    }

    public static Optional<Range> estimate(List<Comparable> comparables, int year, Integer mileageKm) {
        if (comparables.size() < MIN_COMPARABLES) {
            return Optional.empty();
        }
        double[] adjusted = comparables.stream().mapToDouble(comparable -> adjust(comparable, year, mileageKm)).sorted().toArray();
        return Optional.of(new Range(round(percentile(adjusted, 0.5)), round(percentile(adjusted, 0.25)),
                round(percentile(adjusted, 0.75))));
    }

    static double adjust(Comparable comparable, int year, Integer mileageKm) {
        double value = comparable.price().doubleValue()
                       * Math.pow(1 - YEARLY_DEPRECIATION_PERCENT / 100.0, comparable.year() - year);
        if (mileageKm != null && comparable.mileageKm() != null) {
            double change = PER_10000_KM_PERCENT / 100.0 * (comparable.mileageKm() - mileageKm) / 10_000.0;
            value *= 1 + Math.clamp(change, -MAX_MILEAGE_ADJUSTMENT, MAX_MILEAGE_ADJUSTMENT);
        }
        return value;
    }

    /** Linear interpolation between the closest ranks, like Postgres's percentile_cont. */
    static double percentile(double[] sorted, double fraction) {
        double rank = fraction * (sorted.length - 1);
        int below = (int) Math.floor(rank);
        int above = (int) Math.ceil(rank);
        return sorted[below] + (sorted[above] - sorted[below]) * (rank - below);
    }

    /** To 10,000 above a million, to 1,000 below: estimates are not precise to the rupee. */
    static BigDecimal round(double value) {
        int step = value >= 1_000_000 ? 10_000 : 1_000;
        return BigDecimal.valueOf(value).divide(BigDecimal.valueOf(step), 0, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(step));
    }
}
