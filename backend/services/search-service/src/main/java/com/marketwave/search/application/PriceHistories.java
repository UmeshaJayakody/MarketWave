package com.marketwave.search.application;

import com.marketwave.search.application.port.PriceHistoryStore;
import com.marketwave.search.application.port.PriceHistoryStore.Month;
import com.marketwave.search.application.port.PriceHistoryStore.Subject;
import com.marketwave.search.application.port.ResultCache;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * How the asking price of an ad's spec (same make, model and year, with the same fuel and
 * gearbox) moved month by month, from the first such ad on MarketWave to now. Asking prices
 * stand in for sale prices, which are not public.
 */
@Service
public class PriceHistories {

    static final Duration CACHE_TTL = Duration.ofMinutes(10);

    /**
     * @param vehicle  "2023 Genesis GV70", the spec in words (fuel and gearbox are separate)
     * @param adPrice  what this ad asks (or asked, once it has left the market)
     * @param months   oldest first; months without any such ad live are left out
     */
    public record History(UUID adId, String vehicle, String brandName, String modelName, int year, String fuelType,
                          String transmission, String currency, BigDecimal adPrice, boolean adLive, List<Month> months) {
    }

    private final PriceHistoryStore store;
    private final ResultCache cache;
    private final Clock clock;

    public PriceHistories(PriceHistoryStore store, ResultCache cache, Clock clock) {
        this.store = store;
        this.cache = cache;
        this.clock = clock;
    }

    /** The history behind an ad, or empty when the ad is unknown here or nothing like it was ever live. */
    public Optional<History> forAd(UUID adId) {
        return Optional.ofNullable(cache.get("price-history:" + adId, History.class, CACHE_TTL,
                () -> store.subject(adId).map(this::history).orElse(null)));
    }

    private History history(Subject subject) {
        List<Month> months = store.months(subject.spec(), clock.instant());
        if (months.isEmpty()) {
            return null;
        }
        var spec = subject.spec();
        return new History(subject.adId(), spec.year() + " " + subject.brandName() + " " + subject.modelName(),
                subject.brandName(), subject.modelName(), spec.year(), spec.fuelType(), spec.transmission(),
                spec.currency(), subject.price(), subject.live(), months);
    }
}
