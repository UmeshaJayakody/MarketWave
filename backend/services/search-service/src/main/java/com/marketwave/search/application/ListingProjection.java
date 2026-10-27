package com.marketwave.search.application;

import com.marketwave.commons.core.text.Slugs;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.search.application.port.AdDocumentStore;
import com.marketwave.search.application.port.CityGazetteer;
import com.marketwave.search.application.port.PriceHistoryStore;
import com.marketwave.search.application.port.SavedSearchMatcher;
import com.marketwave.search.application.port.WantedMatches;
import com.marketwave.search.domain.AdDocument;
import com.marketwave.search.domain.AdDocument.LocationSource;
import com.marketwave.search.domain.GeoPoint;
import com.marketwave.search.domain.event.SavedSearchMatched;
import com.marketwave.search.domain.event.WantedMatched;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Keeps the read model in step with listing events (the projector of CQRS), and records each
 * asking price for price history. Runs inside the consumer's transaction, together with the
 * inbox row and any alert events, so a failure rolls all of it back and the redelivered
 * event is applied again from scratch.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ListingProjection {

    private static final Logger log = LoggerFactory.getLogger(ListingProjection.class);

    private final AdDocumentStore store;
    private final CityGazetteer gazetteer;
    private final SavedSearchMatcher matcher;
    private final WantedMatches wanted;
    private final PriceHistoryStore prices;
    private final DomainEventPublisher events;
    private final Clock clock;

    public ListingProjection(AdDocumentStore store, CityGazetteer gazetteer, SavedSearchMatcher matcher,
                             WantedMatches wanted, PriceHistoryStore prices, DomainEventPublisher events, Clock clock) {
        this.store = store;
        this.gazetteer = gazetteer;
        this.matcher = matcher;
        this.wanted = wanted;
        this.prices = prices;
        this.events = events;
        this.clock = clock;
    }

    /**
     * The ad went live (first time, or again after a pause): index it, and tell saved searches
     * and wanted requests it fits (each only the first time).
     */
    public void published(ListingSnapshot listing, Instant eventAt) {
        AdDocument document = toDocument(listing, eventAt);
        if (!store.upsert(document, eventAt)) {
            log.debug("Skipped stale ListingPublished for {}", listing.adId());
            return;
        }
        observePrice(listing, eventAt);
        for (SavedSearchMatcher.Match match : matcher.recordMatches(listing.adId(), clock.instant())) {
            events.publish(Topics.SEARCH_EVENTS, new SavedSearchMatched(match.savedSearchId(), match.userId(),
                    match.name(), match.queryString(), listing.adId(), listing.slug(), listing.title(),
                    listing.price(), listing.currency(), listing.city(), listing.coverImageUrl()));
        }
        for (WantedMatches.Match match : wanted.recordAutomatic(listing.adId(), clock.instant())) {
            events.publish(Topics.SEARCH_EVENTS, new WantedMatched(match.requestId(), match.buyerId(), match.title(),
                    listing.adId(), listing.slug(), listing.title(), listing.price(), listing.currency(), listing.city(),
                    listing.coverImageUrl(), false, null));
        }
    }

    /** A live ad changed (price, photos, text): re-index it. No alerts; it is not new. */
    public void updated(ListingSnapshot listing, Instant eventAt) {
        if (!store.upsert(toDocument(listing, eventAt), eventAt)) {
            log.debug("Skipped stale ListingUpdated for {}", listing.adId());
            return;
        }
        observePrice(listing, eventAt);
    }

    /** Paused, sold, expired, sent back to review or removed: out of the results. */
    public void withdrawn(UUID adId, Instant eventAt) {
        if (store.tombstone(adId, eventAt)) {
            prices.ended(adId, eventAt);
        }
    }

    /** The ad asks this price from now on; ads without a full spec or a price have no history. */
    private void observePrice(ListingSnapshot listing, Instant eventAt) {
        String brand = slug(listing.brandSlug(), listing.brandName());
        String model = slug(listing.modelSlug(), listing.modelName());
        if (listing.price() == null || listing.price().signum() <= 0 || listing.currency() == null
                || listing.country() == null || brand == null || model == null) {
            return;
        }
        prices.live(new PriceHistoryStore.Observation(listing.adId(), listing.country(), brand, model,
                listing.manufactureYear(), listing.fuelType(), listing.transmission(), listing.price(),
                listing.currency()), eventAt);
    }

    AdDocument toDocument(ListingSnapshot listing, Instant eventAt) {
        GeoPoint location = null;
        LocationSource source = null;
        if (listing.latitude() != null && listing.longitude() != null) {
            location = new GeoPoint(listing.latitude().doubleValue(), listing.longitude().doubleValue());
            source = LocationSource.AD;
        } else if (listing.city() != null) {
            var city = gazetteer.resolve(listing.country(), listing.city());
            if (city.isPresent()) {
                location = city.get().location();
                source = LocationSource.CITY;
            }
        }
        int photos = listing.imageUrls() == null ? 0 : listing.imageUrls().size();
        return new AdDocument(
                listing.adId(), listing.slug(), listing.ownerId(), listing.storeId(), listing.title(),
                listing.description(), listing.categoryId(), listing.categorySlug(), listing.categoryName(),
                listing.brandId(), slug(listing.brandSlug(), listing.brandName()), listing.brandName(),
                listing.modelId(), slug(listing.modelSlug(), listing.modelName()), listing.modelName(),
                listing.bodyTypeId(), slug(listing.bodyTypeSlug(), listing.bodyTypeName()), listing.bodyTypeName(),
                listing.manufactureYear(), listing.registrationYear(), listing.mileageKm(),
                listing.fuelType(), listing.transmission(), listing.condition(), listing.engineCc(), listing.color(),
                listing.features(), listing.price(), listing.currency(), listing.negotiable(),
                listing.country(), listing.city(), location, source, listing.coverImageUrl(), photos,
                listing.publishedAt() == null ? eventAt : listing.publishedAt(), listing.expiresAt(),
                listing.availability(),
                listing.expectedArrival() == null ? null : YearMonth.parse(listing.expectedArrival()).atDay(1),
                listing.originCountry());
    }

    /** Events published before slugs were added to the snapshot carry names only. */
    private static String slug(String slug, String name) {
        return slug != null ? slug : name == null ? null : Slugs.slugify(name);
    }
}
