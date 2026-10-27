package com.marketwave.search.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.search.application.port.ComparableAds;
import com.marketwave.search.application.port.ComparableAds.Found;
import com.marketwave.search.application.port.ComparableAds.Similarity;
import com.marketwave.search.application.port.ResultCache;
import com.marketwave.search.domain.PriceModel;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Price estimates from comparable live ads, for My Garage (listing-service asks) and for the
 * price badge on ad pages. Looks for the closest comparables first and widens only when
 * there are too few: the same model within a year (and fuel), then within three years, then
 * the same make and body type.
 */
@Service
public class PriceInsights {

    static final int MAX_COMPARABLES = 200;
    static final Duration CACHE_TTL = Duration.ofMinutes(10);
    /** How far from the estimate an asking price still counts as fair. */
    static final int FAIR_PERCENT = 10;

    public enum Confidence { HIGH, MEDIUM, LOW }

    /** A vehicle to value: slugs and enum names as in /vehicles filters (fuel in either form). */
    public record PriceQuestion(String country, String brand, String model, String bodyType, int year, Integer mileageKm,
                                String fuelType) {
    }

    /** @param basis what it is based on, e.g. "14 Toyota Aqua ads from 2016 to 2018" */
    public record PriceEstimate(BigDecimal estimate, BigDecimal low, BigDecimal high, String currency, int comparables,
                                String basis, Confidence confidence) {
    }

    public enum Verdict { BELOW, FAIR, ABOVE }

    /** How an ad's asking price compares with its estimate. */
    public record AdPriceInsight(PriceEstimate estimate, BigDecimal price, int differencePercent, Verdict verdict) {
    }

    private final ComparableAds ads;
    private final ResultCache cache;
    private final Clock clock;

    public PriceInsights(ComparableAds ads, ResultCache cache, Clock clock) {
        this.ads = ads;
        this.cache = cache;
        this.clock = clock;
    }

    public Optional<PriceEstimate> estimate(PriceQuestion question) {
        PriceQuestion valid = validated(question);
        String key = "price:" + String.join(":", valid.country(), valid.brand(), String.valueOf(valid.model()),
                String.valueOf(valid.bodyType()), String.valueOf(valid.year()), String.valueOf(valid.mileageKm()),
                String.valueOf(valid.fuelType()));
        return Optional.ofNullable(cache.get(key, PriceEstimate.class, CACHE_TTL, () -> compute(valid, null).orElse(null)));
    }

    /** The ad's asking price against what similar ads ask; only when the estimate is reasonably sure. */
    public Optional<AdPriceInsight> forAd(UUID adId) {
        return ads.subject(adId).flatMap(subject -> compute(new PriceQuestion(subject.country(), subject.brand(),
                subject.model(), subject.bodyType(), subject.year(), subject.mileageKm(), subject.fuelType()), adId)
                .filter(estimate -> estimate.confidence() != Confidence.LOW)
                .map(estimate -> {
                    int difference = subject.price().subtract(estimate.estimate()).multiply(BigDecimal.valueOf(100))
                            .divide(estimate.estimate(), 0, RoundingMode.HALF_UP).intValue();
                    Verdict verdict = difference < -FAIR_PERCENT ? Verdict.BELOW
                            : difference > FAIR_PERCENT ? Verdict.ABOVE : Verdict.FAIR;
                    return new AdPriceInsight(estimate, subject.price(), difference, verdict);
                }));
    }

    private Optional<PriceEstimate> compute(PriceQuestion question, UUID excludeAdId) {
        record Tier(String model, String bodyType, int yearsAround, String fuel) {
        }
        List<Tier> tiers = new java.util.ArrayList<>();
        if (question.model() != null) {
            tiers.add(new Tier(question.model(), null, 1, question.fuelType()));
            tiers.add(new Tier(question.model(), null, 3, null));
        }
        if (question.bodyType() != null) {
            tiers.add(new Tier(null, question.bodyType(), 2, null));
        }
        for (Tier tier : tiers) {
            int from = question.year() - tier.yearsAround();
            int to = question.year() + tier.yearsAround();
            Found found = ads.find(new Similarity(question.country(), question.brand(), tier.model(), tier.bodyType(),
                    from, to, tier.fuel(), excludeAdId), MAX_COMPARABLES);
            Optional<PriceModel.Range> range = PriceModel.estimate(found.comparables(), question.year(), question.mileageKm());
            if (range.isPresent()) {
                int count = found.comparables().size();
                Confidence confidence = tier.model() != null && tier.yearsAround() == 1 && count >= 8 ? Confidence.HIGH
                        : tier.model() != null && count >= 4 ? Confidence.MEDIUM : Confidence.LOW;
                String what = tier.model() != null ? found.brandName() + " " + found.modelName()
                        : found.brandName() + " " + (found.bodyTypeName() == null ? "" : found.bodyTypeName().toLowerCase(Locale.ROOT));
                String basis = count + " " + what.strip() + " ads from " + from + " to " + to;
                return Optional.of(new PriceEstimate(range.get().estimate(), range.get().low(), range.get().high(),
                        found.currency(), count, basis, confidence));
            }
        }
        return Optional.empty();
    }

    private PriceQuestion validated(PriceQuestion question) {
        int nextYear = clock.instant().atOffset(ZoneOffset.UTC).getYear() + 1;
        if (question.year() < 1950 || question.year() > nextYear) {
            throw new BadRequestException("INVALID_YEAR", "Give a year between 1950 and " + nextYear);
        }
        if (question.brand() == null || question.brand().isBlank() || (question.model() == null && question.bodyType() == null)) {
            throw new BadRequestException("INVALID_QUESTION", "Give a make and a model or body type");
        }
        if (question.mileageKm() != null && question.mileageKm() < 0) {
            throw new BadRequestException("INVALID_MILEAGE", "Mileage cannot be negative");
        }
        String country = question.country() == null || question.country().isBlank() ? CriteriaParser.DEFAULT_COUNTRY
                : question.country().strip().toUpperCase(Locale.ROOT);
        String fuel = question.fuelType() == null || question.fuelType().isBlank() ? null
                : question.fuelType().strip().toUpperCase(Locale.ROOT).replace('-', '_');
        return new PriceQuestion(country, question.brand().strip(), blankToNull(question.model()),
                blankToNull(question.bodyType()), question.year(), question.mileageKm(), fuel);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
