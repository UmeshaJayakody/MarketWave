package com.marketwave.assistant;

import com.marketwave.assistant.api.AssistantController;
import com.marketwave.assistant.domain.Asker;
import com.marketwave.assistant.domain.Chunker;
import com.marketwave.assistant.domain.Topic;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AssistantTest {

    @Nested
    class Chunking {

        @Test
        void eachSectionIsAPieceThatSaysWhereItsFrom() {
            List<Chunker.Piece> pieces = Chunker.split("Pre-orders", """
                    Dealers list vehicles on their way.

                    ## Registering

                    Register with your phone number.

                    ### Deposits

                    Paid to the dealer directly.
                    """);
            assertThat(pieces).extracting(Chunker.Piece::heading).containsExactly(null, "Registering", "Deposits");
            assertThat(pieces.get(0).text()).isEqualTo("Pre-orders\n\nDealers list vehicles on their way.");
            assertThat(pieces.get(1).text()).isEqualTo("Pre-orders: Registering\n\nRegister with your phone number.");
        }

        @Test
        void longSectionsAreCutAtParagraphs() {
            String paragraph = "word ".repeat(200).strip();
            List<Chunker.Piece> pieces = Chunker.split("Long", "## Part\n\n" + paragraph + "\n\n" + paragraph + "\n\n" + paragraph);
            assertThat(pieces).hasSizeGreaterThan(1).allSatisfy(piece -> {
                assertThat(piece.heading()).isEqualTo("Part");
                assertThat(piece.text()).startsWith("Long: Part\n\n").hasSizeLessThanOrEqualTo(1_400 + 20);
            });
        }

        @Test
        void emptySectionsAreSkipped() {
            assertThat(Chunker.split("Empty", "## Nothing here\n\n## Still nothing\n")).isEmpty();
            assertThat(Chunker.split("Empty", null)).isEmpty();
        }
    }

    @Nested
    class Askers {

        @Test
        void anAccountIsCountedByAccountAndCalledByFirstName() {
            UUID id = UUID.randomUUID();
            Asker asker = Asker.signedIn(id, "Malsha Herath", "token", "203.0.113.5");
            assertThat(asker.firstName()).isEqualTo("Malsha");
            assertThat(asker.limitKey()).isEqualTo("user:" + id);
        }

        @Test
        void anAnonymousVisitorIsCountedByAddressNotByTheirBrowsersId() {
            Asker asker = Asker.anonymous("key", "203.0.113.5");
            assertThat(asker.isSignedIn()).isFalse();
            assertThat(asker.limitKey()).isEqualTo("address:203.0.113.5");
        }

        @Test
        void aVisitorsKeyIsAHashOfTheirBrowsersId() {
            String id = UUID.randomUUID().toString();
            String key = AssistantController.visitorKey(id, "203.0.113.5");
            assertThat(key).hasSize(64).doesNotContain(id).isEqualTo(AssistantController.visitorKey(id, "198.51.100.1"));
            // Without a proper id, the address stands in.
            assertThat(AssistantController.visitorKey("nonsense", "203.0.113.5"))
                    .isEqualTo(AssistantController.visitorKey(null, "203.0.113.5"))
                    .isNotEqualTo(key);
        }
    }

    @Nested
    class Topics {

        @Test
        void aQuestionIsAboutWhatItsWordsSay() {
            assertThat(Topic.of("Find an EV charging station in Colombo", true, false)).isEqualTo(Topic.STATIONS);
            assertThat(Topic.of("car wash near Galle", false, false)).isEqualTo(Topic.STATIONS);
            assertThat(Topic.of("Rent a car with a driver in Galle", false, false)).isEqualTo(Topic.RENTALS);
            assertThat(Topic.of("Hire a bus for a school trip to Kandy", false, false)).isEqualTo(Topic.TRIP_BUSES);
            assertThat(Topic.of("Toyota dealers in Kandy", true, false)).isEqualTo(Topic.DEALERS);
            assertThat(Topic.of("diesel van under 25 million near Kandy", true, false)).isEqualTo(Topic.VEHICLES);
            assertThat(Topic.of("How do free ads work?", false, false)).isEqualTo(Topic.HELP);
            assertThat(Topic.of("How much does a hybrid cost?", true, false)).isEqualTo(Topic.HELP);
        }

        @Test
        void aStationWagonIsAVehicleNotAStation() {
            assertThat(Topic.of("Toyota station wagon under 5 million", true, false)).isEqualTo(Topic.VEHICLES);
        }

        @Test
        void aVisitorsOwnThingsOnlyWhenSignedIn() {
            assertThat(Topic.of("Where's my pre-order?", false, true)).isEqualTo(Topic.MY_PREORDERS);
            assertThat(Topic.of("How are my ads doing?", false, true)).isEqualTo(Topic.MY_ADS);
            assertThat(Topic.of("When is my booking at the car wash?", false, true)).isEqualTo(Topic.MY_BOOKINGS);
            assertThat(Topic.of("Where's my pre-order?", false, false)).isEqualTo(Topic.HELP);
        }

        @Test
        void detailsComeFromTheWordsToo() {
            assertThat(Topic.stationType("EV charging in Colombo")).isEqualTo("CHARGING");
            assertThat(Topic.stationType("a car wash")).isEqualTo("WASH");
            assertThat(Topic.stationType("full service near Kandy")).isEqualTo("SERVICE");
            assertThat(Topic.withDriver("rent a van with a driver")).isTrue();
            assertThat(Topic.withDriver("self drive car in Galle")).isFalse();
            assertThat(Topic.withDriver("rent a car")).isNull();
        }
    }
}
