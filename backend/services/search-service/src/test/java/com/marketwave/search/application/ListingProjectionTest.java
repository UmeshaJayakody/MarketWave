package com.marketwave.search.application;

import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.search.application.port.AdDocumentStore;
import com.marketwave.search.application.port.CityGazetteer;
import com.marketwave.search.application.port.PriceHistoryStore;
import com.marketwave.search.application.port.SavedSearchMatcher;
import com.marketwave.search.application.port.WantedMatches;
import com.marketwave.search.application.port.SavedSearchMatcher.Match;
import com.marketwave.search.domain.AdDocument;
import com.marketwave.search.domain.AdDocument.LocationSource;
import com.marketwave.search.domain.City;
import com.marketwave.search.domain.GeoPoint;
import com.marketwave.search.domain.event.SavedSearchMatched;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListingProjectionTest {

    private static final Instant NOW = Instant.parse("2026-06-16T10:00:00Z");
    private static final Instant EVENT_AT = NOW.minusSeconds(5);

    @Mock
    private AdDocumentStore store;
    @Mock
    private CityGazetteer gazetteer;
    @Mock
    private SavedSearchMatcher matcher;
    @Mock
    private WantedMatches wanted;
    @Mock
    private PriceHistoryStore prices;
    @Mock
    private DomainEventPublisher events;

    private ListingProjection projection() {
        return new ListingProjection(store, gazetteer, matcher, wanted, prices, events, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    static ListingSnapshot listing(UUID adId, BigDecimal latitude, BigDecimal longitude) {
        return new ListingSnapshot(adId, "2017-toyota-aqua-" + adId.toString().substring(30), UUID.randomUUID(), null,
                "2017 Toyota Aqua G", "One owner", 1, "cars", "Cars", 1, null, "Toyota", 1, null, "Aqua", 2, null,
                "Hatchback", 2017, 2018, 62000, "HYBRID", "AUTOMATIC", "USED", 1500, "White",
                List.of("air_conditioning"), new BigDecimal("6750000"), "LKR", true, "LK", "Kandy", latitude,
                longitude, "http://media/cover.jpg", List.of("http://media/1.jpg", "http://media/2.jpg"), null, null,
                null, null, null);
    }

    @Test
    void publishingIndexesTheAdAndAlertsMatchingSavedSearches() {
        UUID adId = UUID.randomUUID();
        UUID searchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(store.upsert(any(), eq(EVENT_AT))).thenReturn(true);
        when(gazetteer.resolve("LK", "Kandy")).thenReturn(Optional.of(
                new City("LK", "kandy", "Kandy", "Kandy", new GeoPoint(7.29, 80.63))));
        when(matcher.recordMatches(adId, NOW)).thenReturn(List.of(new Match(searchId, userId, "Aqua", "brand=toyota")));

        projection().published(listing(adId, null, null), EVENT_AT);

        ArgumentCaptor<SavedSearchMatched> alert = ArgumentCaptor.forClass(SavedSearchMatched.class);
        verify(events).publish(eq(Topics.SEARCH_EVENTS), alert.capture());
        assertThat(alert.getValue().userId()).isEqualTo(userId);
        assertThat(alert.getValue().adId()).isEqualTo(adId);
        assertThat(alert.getValue().aggregateId()).isEqualTo(searchId.toString());
    }

    @Test
    void aPreOrderKeepsItsArrivalMonthAndOrigin() {
        ListingSnapshot aqua = listing(UUID.randomUUID(), new BigDecimal("7.1"), new BigDecimal("80.1"));
        ListingSnapshot preOrder = new ListingSnapshot(aqua.adId(), aqua.slug(), aqua.ownerId(), UUID.randomUUID(),
                aqua.title(), aqua.description(), aqua.categoryId(), aqua.categorySlug(), aqua.categoryName(),
                aqua.brandId(), aqua.brandSlug(), aqua.brandName(), aqua.modelId(), aqua.modelSlug(), aqua.modelName(),
                aqua.bodyTypeId(), aqua.bodyTypeSlug(), aqua.bodyTypeName(), aqua.manufactureYear(),
                aqua.registrationYear(), aqua.mileageKm(), aqua.fuelType(), aqua.transmission(), aqua.condition(),
                aqua.engineCc(), aqua.color(), aqua.features(), aqua.price(), aqua.currency(), aqua.negotiable(),
                aqua.country(), aqua.city(), aqua.latitude(), aqua.longitude(), aqua.coverImageUrl(), aqua.imageUrls(),
                null, null, "PRE_ORDER", "2027-03", "JP");

        AdDocument document = projection().toDocument(preOrder, EVENT_AT);

        assertThat(document.availability()).isEqualTo(AdDocument.PRE_ORDER);
        assertThat(document.expectedArrival()).isEqualTo(java.time.LocalDate.of(2027, 3, 1));
        assertThat(document.originCountry()).isEqualTo("JP");
    }

    @Test
    void anEventFromBeforePreOrdersIsInStock() {
        AdDocument document = projection().toDocument(listing(UUID.randomUUID(), new BigDecimal("7.1"),
                new BigDecimal("80.1")), EVENT_AT);

        assertThat(document.availability()).isEqualTo(AdDocument.IN_STOCK);
        assertThat(document.expectedArrival()).isNull();
    }

    @Test
    void aStaleEventChangesNothingAndAlertsNobody() {
        when(store.upsert(any(), eq(EVENT_AT))).thenReturn(false);
        UUID adId = UUID.randomUUID();

        projection().published(listing(adId, new BigDecimal("7.1"), new BigDecimal("80.1")), EVENT_AT);

        verify(matcher, never()).recordMatches(any(), any());
        verify(events, never()).publish(any(), any());
        verify(prices, never()).live(any(), any());
    }

    @Test
    void recordsWhatTheAdAsksUnderItsSpec() {
        UUID adId = UUID.randomUUID();
        when(store.upsert(any(), eq(EVENT_AT))).thenReturn(true);

        projection().updated(listing(adId, new BigDecimal("7.1"), new BigDecimal("80.1")), EVENT_AT);

        verify(prices).live(new PriceHistoryStore.Observation(adId, "LK", "toyota", "aqua", 2017, "HYBRID", "AUTOMATIC",
                new BigDecimal("6750000"), "LKR"), EVENT_AT);
    }

    @Test
    void anAdLeavingTheMarketEndsItsPricePeriodUnlessTheEventIsStale() {
        UUID adId = UUID.randomUUID();
        UUID stale = UUID.randomUUID();
        when(store.tombstone(adId, EVENT_AT)).thenReturn(true);
        when(store.tombstone(stale, EVENT_AT)).thenReturn(false);

        projection().withdrawn(adId, EVENT_AT);
        projection().withdrawn(stale, EVENT_AT);

        verify(prices).ended(adId, EVENT_AT);
        verify(prices, never()).ended(eq(stale), any());
    }

    @Test
    void usesTheAdsOwnCoordinatesBeforeTheCityCentre() {
        AdDocument document = projection().toDocument(listing(UUID.randomUUID(), new BigDecimal("7.1"), new BigDecimal("80.1")), EVENT_AT);

        assertThat(document.location()).isEqualTo(new GeoPoint(7.1, 80.1));
        assertThat(document.locationSource()).isEqualTo(LocationSource.AD);
        verify(gazetteer, never()).resolve(any(), any());
    }

    @Test
    void fillsInWhatOlderEventsDidNotCarry() {
        AdDocument document = projection().toDocument(listing(UUID.randomUUID(), null, null), EVENT_AT);

        assertThat(document.brandSlug()).isEqualTo("toyota");
        assertThat(document.bodyTypeSlug()).isEqualTo("hatchback");
        assertThat(document.publishedAt()).isEqualTo(EVENT_AT);
        assertThat(document.photoCount()).isEqualTo(2);
        assertThat(document.location()).isNull();
    }
}
