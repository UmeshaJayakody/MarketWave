package com.marketwave.search.domain.query;

import com.marketwave.search.domain.query.QueryInterpreter.Place;
import com.marketwave.search.domain.query.Vocabulary.MakeModel;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class QueryInterpreterTest {

    private static final Map<String, Place> PLACES = Map.of(
            "kandy", new Place("kandy", "Kandy"),
            "colombo", new Place("colombo", "Colombo"),
            "nuwara eliya", new Place("nuwara-eliya", "Nuwara Eliya"));

    private final QueryInterpreter interpreter = new QueryInterpreter(
            Vocabulary.of(List.of(
                    new MakeModel("toyota", "Toyota", "aqua", "Aqua"),
                    new MakeModel("toyota", "Toyota", "land-cruiser-prado", "Land Cruiser Prado"),
                    new MakeModel("nissan", "Nissan", "x-trail", "X-Trail"),
                    new MakeModel("honda", "Honda", "vezel", "Vezel"),
                    new MakeModel("suzuki", "Suzuki", "wagon-r", "Wagon R"))),
            name -> Optional.ofNullable(PLACES.get(name)));

    /** "body=suv;priceMax=8000000" from a map, ordered by key. */
    private static String filters(QueryInterpretation interpretation) {
        return interpretation.filters().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + entry.getValue()).collect(Collectors.joining(";"));
    }

    private static String expected(String spec) {
        return Arrays.stream(spec.split(";")).sorted().collect(Collectors.joining(";"));
    }

    @Test
    void readsTheExampleSentence() {
        QueryInterpretation reading = interpreter.interpret("Family SUV under 8 million near Kandy");

        assertThat(filters(reading)).isEqualTo(expected("body=suv;priceMax=8000000;near=kandy;radiusKm=25"));
        assertThat(reading.keywords()).isEqualTo("family");
        assertThat(reading.understood()).extracting(QueryInterpretation.Understood::label)
                .containsExactly("SUV", "Under 8 million", "Near Kandy (25 km)");
        assertThat(reading.source()).isEqualTo(QueryInterpretation.Source.RULES);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            toyota aqua 2017                         | brand=toyota;model=aqua;yearMin=2017;yearMax=2017
            aqua                                     | brand=toyota;model=aqua
            land cruiser prado 2015 or newer         | brand=toyota;model=land-cruiser-prado;yearMin=2015
            Nissan X-Trail after 2016                | brand=nissan;model=x-trail;yearMin=2017
            hybrid hatchback between 2015 and 2018   | fuel=hybrid;body=hatchback;yearMin=2015;yearMax=2018
            vezel 2016-2018 automatic                | brand=honda;model=vezel;yearMin=2016;yearMax=2018;transmission=automatic
            cars before 2010                         | yearMax=2009
            nothing older than 2015                  | yearMin=2015
            not newer than 2012                      | yearMax=2012
            wagon r 5-8 million                      | brand=suzuki;model=wagon-r;priceMin=5000000;priceMax=8000000
            between 3 and 4.5 million                | priceMin=3000000;priceMax=4500000
            Rs 2,500,000 to 3,000,000                | priceMin=2500000;priceMax=3000000
            three wheeler under 9 lakhs              | category=three-wheelers;priceMax=900000
            aqua 6.5m                                | brand=toyota;model=aqua;priceMax=6500000
            aqua 6500000                             | brand=toyota;model=aqua;priceMax=6500000
            van over 4 million                       | body=van;priceMin=4000000
            around 8 million                         | priceMin=6800000;priceMax=9200000
            under eight million                      | priceMax=8000000
            seven seater under twenty lakhs          | priceMax=2000000
            diesel double cab under 60000 km         | fuel=diesel;body=double-cab;mileageMax=60000
            plug-in hybrid low mileage               | fuel=plugin-hybrid;mileageMax=50000
            brand new electric                       | condition=brand-new;fuel=electric
            reconditioned suvs in nuwara eliya       | condition=reconditioned;body=suv;near=nuwara-eliya;radiusKm=25
            suv within 10 km of colombo              | body=suv;near=colombo;radiusKm=10
            manual motorbike colombo                 | transmission=manual;category=motorcycles;near=colombo;radiusKm=25
            toyota aqua                              | brand=toyota;model=aqua
            """)
    void understands(String query, String spec) {
        assertThat(filters(interpreter.interpret(query))).isEqualTo(expected(spec));
    }

    @Nested
    class LeavesAlone {

        @Test
        void wordsItDoesNotKnowBecomeKeywords() {
            QueryInterpretation reading = interpreter.interpret("red 7 seater with sunroof");
            assertThat(reading.filters()).isEmpty();
            assertThat(reading.keywords()).isEqualTo("red 7 seater sunroof");
            assertThat(reading.understoodAnything()).isFalse();
        }

        @Test
        void smallNumbersWithoutAUnitAreNotPrices() {
            QueryInterpretation reading = interpreter.interpret("under 8 owners");
            assertThat(reading.filters()).isEmpty();
            assertThat(reading.keywords()).isEqualTo("8 owners");
        }

        @Test
        void aModelNumberIsNotAPrice() {
            assertThat(interpreter.interpret("4x4 diesel").filters()).containsOnly(
                    Map.entry("body", "suv"), Map.entry("fuel", "diesel"));
        }

        @Test
        void unknownPlacesStayKeywords() {
            QueryInterpretation reading = interpreter.interpret("suv near atlantis");
            assertThat(reading.filters()).containsOnly(Map.entry("body", "suv"));
            assertThat(reading.keywords()).isEqualTo("atlantis");
        }

        @Test
        void aContradictionKeepsTheFirstReading() {
            QueryInterpretation reading = interpreter.interpret("petrol or diesel");
            assertThat(reading.filters()).containsOnly(Map.entry("fuel", "petrol"));
            assertThat(reading.keywords()).isEqualTo("diesel");
        }

        @Test
        void nothingTypedMeansNothingUnderstood() {
            assertThat(interpreter.interpret("  ").filters()).isEmpty();
            assertThat(interpreter.interpret(null).keywords()).isNull();
        }
    }
}
