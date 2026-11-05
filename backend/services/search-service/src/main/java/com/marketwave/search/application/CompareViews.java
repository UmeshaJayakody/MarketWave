package com.marketwave.search.application;

import com.marketwave.search.application.PriceInsights.AdPriceInsight;
import com.marketwave.search.domain.AdDocument;
import com.marketwave.search.domain.SearchHit;
import com.marketwave.search.domain.compare.Differences.Difference;
import com.marketwave.search.domain.compare.WriteUp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What the comparison API returns. "left" and "right" are the order the page asked for. */
public final class CompareViews {

    private CompareViews() {
    }

    /**
     * One vehicle's facts, read live from the ad.
     *
     * @param live    false once it's sold or removed: shown as no longer for sale
     * @param dealer  posted by a dealer's store (else a private seller)
     * @param insight how its price compares with similar ads; null when MarketWave can't say
     */
    public record AdFacts(UUID id, String slug, String title, String brand, String model, String categorySlug,
                          String categoryName, int year, Integer registrationYear, Integer mileageKm, String fuelType,
                          String transmission, String condition, Integer engineCc, String bodyType, String color,
                          List<String> features, BigDecimal price, String currency, boolean negotiable, String city,
                          boolean dealer, String coverImageUrl, int photoCount, boolean live, Instant publishedAt,
                          String availability, AdPriceInsight insight) {

        static AdFacts of(AdDocument ad, boolean live, AdPriceInsight insight) {
            return new AdFacts(ad.adId(), ad.slug(), ad.title(), ad.brandName(), ad.modelName(), ad.categorySlug(),
                    ad.categoryName(), ad.manufactureYear(), ad.registrationYear(), ad.mileageKm(), ad.fuelType(),
                    ad.transmission(), ad.condition(), ad.engineCc(), ad.bodyTypeName(), ad.color(), ad.features(), ad.price(),
                    ad.currency(), ad.negotiable(), ad.city(), ad.storeId() != null, ad.coverImageUrl(), ad.photoCount(), live,
                    ad.publishedAt(), ad.availability(), insight);
        }
    }

    /**
     * Where the AI write-up stands, and the write-up when it's ready (sides as the page shows them).
     *
     * @param status READY; GENERATING (ask again shortly); NONE or STALE (not written for these
     *               ads as they are now: start it); FAILED (the last try didn't work); NOT_FOR_SALE
     *               (one of them is sold or removed: nothing to write); UNAVAILABLE (no AI model)
     */
    public record WriteUpState(String status, WriteUp content, String model, Instant writtenAt) {

        static WriteUpState of(String status) {
            return new WriteUpState(status, null, null, null);
        }
    }

    /** @param alternatives live vehicles like the one no longer for sale, to compare instead */
    public record CompareView(AdFacts left, AdFacts right, List<Difference> differences, WriteUpState writeUp,
                              List<SearchHit> alternatives) {
    }

    public record PopularSide(String slug, String title, String imageUrl, BigDecimal price, String currency, int year) {
    }

    public record PopularComparison(PopularSide left, PopularSide right, int views) {
    }
}
