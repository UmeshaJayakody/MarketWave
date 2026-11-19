package com.marketwave.assistant;

import com.marketwave.assistant.api.AssistantController;
import com.marketwave.assistant.domain.Asker;
import com.marketwave.assistant.domain.Chunker;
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
}
