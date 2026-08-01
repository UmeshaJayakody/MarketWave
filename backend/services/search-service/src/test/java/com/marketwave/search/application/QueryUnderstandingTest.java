package com.marketwave.search.application;

import com.marketwave.search.application.SearchViews.UnderstandView;
import com.marketwave.search.application.port.CityGazetteer;
import com.marketwave.search.application.port.QueryReader;
import com.marketwave.search.application.port.QueryReader.Reading;
import com.marketwave.search.application.port.ResultCache;
import com.marketwave.search.domain.City;
import com.marketwave.search.domain.GeoPoint;
import com.marketwave.search.domain.query.QueryInterpretation.Source;
import com.marketwave.search.domain.query.Vocabulary.MakeModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QueryUnderstandingTest {

    private final CityGazetteer gazetteer = mock(CityGazetteer.class);
    private final QueryReader reader = mock(QueryReader.class);
    /** A map instead of Redis; like the real cache, a null from the loader is not kept. */
    private final Map<String, Object> cached = new HashMap<>();
    private final ResultCache cache = new ResultCache() {
        @Override
        public <T> T get(String key, Class<T> type, java.time.Duration ttl, java.util.function.Supplier<T> loader) {
            if (cached.containsKey(key)) {
                return type.cast(cached.get(key));
            }
            T value = loader.get();
            if (value != null) {
                cached.put(key, value);
            }
            return value;
        }
    };
    private QueryUnderstanding understanding;

    @BeforeEach
    void setUp() {
        when(gazetteer.bySlug(eq("LK"), anyString())).thenReturn(Optional.empty());
        when(gazetteer.bySlug("LK", "galle")).thenReturn(Optional.of(new City("LK", "galle", "Galle", "Galle",
                new GeoPoint(6.05, 80.22))));
        understanding = new QueryUnderstanding(
                () -> List.of(new MakeModel("toyota", "Toyota", "noah", "Noah"), new MakeModel("honda", "Honda", "vezel", "Vezel")),
                gazetteer, reader, cache, Clock.fixed(Instant.parse("2026-07-23T08:00:00Z"), ZoneOffset.UTC));
    }

    private static Reading reading(String make, String model, String body, String fuel, Long priceMax, Integer yearMin,
                                   String place) {
        return new Reading(make, model, body, fuel, null, null, null, priceMax, yearMin, null, null, place, null);
    }

    @Test
    void withoutAModelTheRulesAnswer() {
        when(reader.available()).thenReturn(false);

        UnderstandView view = understanding.understand("hybrid suv under 8 million", null);

        assertThat(view.filters()).containsExactly(Map.entry("fuel", "hybrid"), Map.entry("body", "suv"),
                Map.entry("priceMax", "8000000"));
        assertThat(view.source()).isEqualTo(Source.RULES);
        assertThat(view.queryString()).isEqualTo("fuel=hybrid&body=suv&priceMax=8000000");
    }

    @Test
    void theModelAddsWhatTheRulesMissedAndIsCheckedAgainstTheVocabulary() {
        when(reader.available()).thenReturn(true);
        when(reader.read("room for my big family near galle, nothing older than 2015"))
                .thenReturn(Optional.of(reading("Toyota", "Noah", "minivan", "HYBRID", null, 2015, "Galle")));

        UnderstandView view = understanding.understand("room for my big family near galle, nothing older than 2015", "lk");

        // The rules read the place; the model added the model, body type, fuel and year.
        assertThat(view.filters()).containsEntry("near", "galle").containsEntry("brand", "toyota")
                .containsEntry("model", "noah").containsEntry("body", "minivan").containsEntry("fuel", "hybrid")
                .containsEntry("yearMin", "2015");
        assertThat(view.source()).isEqualTo(Source.AI);
        assertThat(view.understood()).extracting(understood -> understood.label())
                .contains("Toyota Noah", "Minivan / MPV", "Hybrid", "2015 or newer");
        assertThat(view.queryString()).contains("q=").contains("smart=1");
    }

    @Test
    void theModelNeverOverridesTheRulesOrAddsUnknownThings() {
        when(reader.available()).thenReturn(true);
        when(reader.read("diesel vezel under 5 million"))
                .thenReturn(Optional.of(new Reading("Ferrari", "Enzo", "spaceship", "NUCLEAR", "AUTOMATIC", "used",
                        null, 9_000_000L, 1800, null, -5, "Atlantis", null)));

        UnderstandView view = understanding.understand("diesel vezel under 5 million", null);

        assertThat(view.filters()).containsEntry("fuel", "diesel").containsEntry("model", "vezel")
                .containsEntry("priceMax", "5000000").containsEntry("transmission", "automatic")
                .containsEntry("condition", "used")
                .doesNotContainKeys("yearMin", "mileageMax", "near", "body");
    }

    @Test
    void aFailedModelGivesTheRulesAnswerAndIsAskedAgainNextTime() {
        when(reader.available()).thenReturn(true);
        when(reader.read("big family car")).thenReturn(Optional.empty())
                .thenReturn(Optional.of(reading(null, null, "minivan", null, null, null, null)));

        assertThat(understanding.understand("big family car", null).source()).isEqualTo(Source.RULES);
        assertThat(understanding.understand("big family car", null).filters()).containsEntry("body", "minivan");
        assertThat(understanding.understand("big family car", null).source()).isEqualTo(Source.AI);
        verify(reader, times(2)).read("big family car");
    }
}
