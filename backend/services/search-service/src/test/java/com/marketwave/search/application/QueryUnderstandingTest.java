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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
    void rulesOnlyNeverAsksTheModel() {
        when(reader.available()).thenReturn(true);

        UnderstandView view = understanding.understand("hybrid suv under 8 million", null, true);

        assertThat(view.filters()).containsEntry("fuel", "hybrid").containsEntry("body", "suv");
        assertThat(view.source()).isEqualTo(Source.RULES);
        verify(reader, never()).read(any());
    }

    @Test
    void theModelAddsWhatTheRulesMissed() {
        when(reader.available()).thenReturn(true);
        when(reader.read("room for my big family near galle, cheap to run"))
                .thenReturn(Optional.of(new Reading(null, null, "minivan", "HYBRID", null, null, null, 8_000_000L,
                        null, null, null, "Galle", "family")));

        UnderstandView view = understanding.understand("room for my big family near galle, cheap to run", "lk");

        // The rules read the place; the model added what the sentence implies. Its budget was never written.
        assertThat(view.filters()).containsEntry("near", "galle").containsEntry("body", "minivan")
                .containsEntry("fuel", "hybrid").doesNotContainKey("priceMax");
        assertThat(view.source()).isEqualTo(Source.AI);
        assertThat(view.understood()).extracting(understood -> understood.label())
                .contains("Minivan / MPV", "Hybrid");
        assertThat(view.queryString()).contains("q=").contains("smart=1");
    }

    @Test
    void whatTheModelMakesUpIsDropped() {
        when(reader.available()).thenReturn(true);
        // What a 1.5B model really answered for this sentence: everything but the body type invented.
        when(reader.read("room for my big family")).thenReturn(Optional.of(new Reading("Toyota", null, "minivan",
                "HYBRID", "AUTOMATIC", "BRAND_NEW", 500_000L, 1_000_000L, 2015, 2020, 100_000, "Galle", null)));

        UnderstandView view = understanding.understand("room for my big family", null);

        assertThat(view.filters()).containsOnly(Map.entry("body", "minivan"));
        assertThat(view.source()).isEqualTo(Source.AI);
    }

    @Test
    void aBodyTypeNeedsAWordThatImpliesItAndNoRangeIsDoubled() {
        when(reader.available()).thenReturn(true);
        // Also really answered: a guessed body type, and the year the rules read reused as a maximum.
        when(reader.read("nothing older than 2015, a weekend car")).thenReturn(Optional.of(new Reading(null, null, "sedan",
                null, null, null, null, null, 2015, 2015, null, null, null)));

        UnderstandView view = understanding.understand("nothing older than 2015, a weekend car", null);

        assertThat(view.filters()).containsOnly(Map.entry("yearMin", "2015"));
        assertThat(view.source()).isEqualTo(Source.RULES);
    }

    @Test
    void anAmountCountsOnlyInTheUnitTheSentenceUses() {
        when(reader.available()).thenReturn(true);
        when(reader.read("something for rough roads, at most eight million")).thenReturn(Optional.of(new Reading(null, null,
                "suv", null, null, null, 800_000L, 8_000_000L, null, null, null, null, null)));

        UnderstandView view = understanding.understand("something for rough roads, at most eight million", null);

        // The rules read the budget; the model's 8 lakhs minimum is not what was written.
        assertThat(view.filters()).containsOnly(Map.entry("priceMax", "8000000"), Map.entry("body", "suv"));
    }

    @Test
    void makesAndModelsCountWhenTheSentenceNamesThem() {
        when(reader.available()).thenReturn(true);
        when(reader.read("a noah, seven seats")).thenReturn(Optional.of(reading("Toyota", "Noah", "minivan", null, null, null, null)));

        // The model is named; once it is known, the body type follows from it rather than the reading.
        assertThat(understanding.understand("a noah, seven seats", null).filters())
                .containsOnly(Map.entry("brand", "toyota"), Map.entry("model", "noah"));
    }

    @Test
    void theModelNeverOverridesTheRulesOrAddsUnknownThings() {
        when(reader.available()).thenReturn(true);
        when(reader.read("diesel vezel under 5 million"))
                .thenReturn(Optional.of(new Reading("Ferrari", "Enzo", "spaceship", "NUCLEAR", "AUTOMATIC", "used",
                        null, 9_000_000L, 1800, null, -5, "Atlantis", null)));

        UnderstandView view = understanding.understand("diesel vezel under 5 million", null);

        assertThat(view.filters()).containsEntry("fuel", "diesel").containsEntry("model", "vezel")
                .containsEntry("priceMax", "5000000")
                .doesNotContainKeys("transmission", "condition", "yearMin", "mileageMax", "near", "body");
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
