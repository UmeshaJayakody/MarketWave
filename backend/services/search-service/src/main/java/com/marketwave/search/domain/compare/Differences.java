package com.marketwave.search.domain.compare;

import com.marketwave.search.domain.AdDocument;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What sets two vehicles apart, worked out in code rather than by a model: the cheaper, the
 * newer, the fewer kilometres, the newer condition, the more features. Engine size differs
 * without either being better. The page highlights these; the write-up is told them too.
 */
public final class Differences {

    /** Which side is better on a fact: as the page shows them, left and right. */
    public enum Side { LEFT, RIGHT }

    /**
     * @param fact   price, year, mileage, condition, features or engine
     * @param better the side that wins, or null when neither does (a bigger engine isn't better)
     * @param by     how much: an amount, years, kilometres, features or cc
     * @param unit   the currency for a price, else years, km, features or cc; null for condition
     */
    public record Difference(String fact, Side better, BigDecimal by, String unit) {
    }

    private static final Map<String, Integer> CONDITION_RANK = Map.of("BRAND_NEW", 3, "RECONDITIONED", 2, "USED", 1);

    private Differences() {
    }

    public static List<Difference> between(AdDocument left, AdDocument right) {
        List<Difference> differences = new ArrayList<>();
        if (left.price() != null && right.price() != null && left.currency() != null && left.currency().equals(right.currency())) {
            int order = left.price().compareTo(right.price());
            if (order != 0) {
                differences.add(new Difference("price", order < 0 ? Side.LEFT : Side.RIGHT,
                        left.price().subtract(right.price()).abs(), left.currency()));
            }
        }
        if (left.manufactureYear() != right.manufactureYear()) {
            differences.add(new Difference("year", left.manufactureYear() > right.manufactureYear() ? Side.LEFT : Side.RIGHT,
                    BigDecimal.valueOf(Math.abs(left.manufactureYear() - right.manufactureYear())), "years"));
        }
        if (left.mileageKm() != null && right.mileageKm() != null && !left.mileageKm().equals(right.mileageKm())) {
            differences.add(new Difference("mileage", left.mileageKm() < right.mileageKm() ? Side.LEFT : Side.RIGHT,
                    BigDecimal.valueOf(Math.abs(left.mileageKm() - right.mileageKm())), "km"));
        }
        int leftCondition = CONDITION_RANK.getOrDefault(left.condition(), 0);
        int rightCondition = CONDITION_RANK.getOrDefault(right.condition(), 0);
        if (leftCondition > 0 && rightCondition > 0 && leftCondition != rightCondition) {
            differences.add(new Difference("condition", leftCondition > rightCondition ? Side.LEFT : Side.RIGHT, null, null));
        }
        int leftFeatures = left.features().size();
        int rightFeatures = right.features().size();
        if (leftFeatures != rightFeatures) {
            differences.add(new Difference("features", leftFeatures > rightFeatures ? Side.LEFT : Side.RIGHT,
                    BigDecimal.valueOf(Math.abs(leftFeatures - rightFeatures)), "features"));
        }
        if (left.engineCc() != null && right.engineCc() != null && !left.engineCc().equals(right.engineCc())) {
            differences.add(new Difference("engine", null, BigDecimal.valueOf(Math.abs(left.engineCc() - right.engineCc())), "cc"));
        }
        return differences;
    }
}
