package com.marketwave.search.domain.compare;

import com.marketwave.search.domain.compare.Differences.Difference;
import com.marketwave.search.domain.compare.Differences.Side;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Keeps a write-up's pros and cons on the right vehicle. Small models know which facts matter
 * but often hang them on the wrong one ("three years newer" under the older car), and the code
 * already knows who wins each difference. A strength that belongs to the other vehicle, or a
 * weak point that's really a strength, is dropped.
 */
public final class ClaimCheck {

    /** For each fact, the words that say a vehicle wins it and the words that say it loses it. */
    private record Wording(Pattern wins, Pattern loses) {
    }

    private static final Map<String, Wording> WORDING = Map.of(
            "price", wording("cheaper|less expensive|lower price|costs less|more affordable",
                    "more expensive|pricier|costs more|higher price"),
            "year", wording("newer|more recent|younger", "older"),
            "mileage", wording("fewer (?:km|kilometres|kilometers|miles)|(?:km|kilometres|kilometers|miles) fewer|less mileage"
                            + "|lower mileage|less driven|fewer on the clock",
                    "more (?:km|kilometres|kilometers|miles)|(?:km|kilometres|kilometers|miles) more|higher mileage|more mileage"
                            + "|more on the clock"),
            "features", wording("more features", "fewer features"));

    private ClaimCheck() {
    }

    /** @param differences worked out with the pair's first vehicle on the LEFT */
    public static WriteUp check(WriteUp writeUp, List<Difference> differences) {
        Predicate<String> wrongFirstPro = wrong(differences, Side.LEFT, true);
        Predicate<String> wrongFirstCon = wrong(differences, Side.LEFT, false);
        Predicate<String> wrongSecondPro = wrong(differences, Side.RIGHT, true);
        Predicate<String> wrongSecondCon = wrong(differences, Side.RIGHT, false);
        return new WriteUp(writeUp.summary(), drop(writeUp.firstPros(), wrongFirstPro), drop(writeUp.firstCons(), wrongFirstCon),
                writeUp.firstGoodFor(), writeUp.firstChecks(), drop(writeUp.secondPros(), wrongSecondPro),
                drop(writeUp.secondCons(), wrongSecondCon), writeUp.secondGoodFor(), writeUp.secondChecks(),
                writeUp.generalKnowledge(), writeUp.verdict(), writeUp.verdictReason());
    }

    /**
     * Whether a pro (or con) of {@code side} gets a difference wrong: a pro that names a weakness
     * or a win the vehicle doesn't have, a con that names a strength or a loss it doesn't have.
     */
    private static Predicate<String> wrong(List<Difference> differences, Side side, boolean pro) {
        return item -> {
            String text = item.toLowerCase(Locale.ROOT);
            for (Difference difference : differences) {
                Wording wording = WORDING.get(difference.fact());
                if (wording == null || difference.better() == null) {
                    continue;
                }
                boolean wins = difference.better() == side;
                boolean saysWins = wording.wins().matcher(text).find();
                boolean saysLoses = wording.loses().matcher(text).find();
                // A pro that's a weakness, or a win it doesn't have; a con that's a strength, or a loss it doesn't have.
                if (pro && (saysLoses || (saysWins && !wins))) {
                    return true;
                }
                if (!pro && (saysWins || (saysLoses && wins))) {
                    return true;
                }
            }
            return false;
        };
    }

    private static List<String> drop(List<String> items, Predicate<String> wrong) {
        return items.stream().filter(wrong.negate()).toList();
    }

    private static Wording wording(String wins, String loses) {
        return new Wording(Pattern.compile("\\b(?:" + wins + ")\\b"), Pattern.compile("\\b(?:" + loses + ")\\b"));
    }
}
