package com.marketwave.chat.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversationTest {

    private static final Instant T0 = Instant.parse("2026-06-29T08:00:00Z");

    private final UUID buyer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();
    private final Conversation conversation = new Conversation(
            new Conversation.AdSnapshot(UUID.randomUUID(), "Toyota Aqua 2017", "toyota-aqua-2017", null,
                    new BigDecimal("6750000"), "LKR"),
            buyer, "Nimal", seller, "Kamal", null, T0);

    private Message say(UUID from, String text) {
        return conversation.append(from, UUID.randomUUID(), text, T0.plusSeconds(conversation.getLastSeq() + 1));
    }

    @Test
    void cannotMessageYourself() {
        assertThatThrownBy(() -> new Conversation(new Conversation.AdSnapshot(UUID.randomUUID(), "t", "s", null, null, null),
                seller, "Kamal", seller, "Kamal", null, T0))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("your own vehicle");
    }

    @Nested
    class Appending {

        @Test
        void numbersMessagesInOrderAndUpdatesThePreview() {
            Message first = say(buyer, "Is it still available?");
            Message second = say(seller, "Yes,\n\n\n\nit is.  Come and see it");

            assertThat(first.getSeq()).isEqualTo(1);
            assertThat(second.getSeq()).isEqualTo(2);
            assertThat(second.getBody()).isEqualTo("Yes,\n\nit is.  Come and see it");
            assertThat(conversation.getLastMessagePreview()).isEqualTo("Yes, it is. Come and see it");
            assertThat(conversation.getLastMessageSenderId()).isEqualTo(seller);
        }

        @Test
        void countsUnreadForTheOtherSideOnly() {
            say(buyer, "Hello");
            say(buyer, "Is the price negotiable?");

            assertThat(conversation.unreadFor(seller)).isEqualTo(2);
            assertThat(conversation.unreadFor(buyer)).isZero();
        }

        @Test
        void replyingMeansYouHaveReadEverythingBefore() {
            say(buyer, "Hello");
            say(buyer, "Still there?");
            say(seller, "Yes");

            assertThat(conversation.unreadFor(seller)).isZero();
            assertThat(conversation.readSeqOf(seller)).isEqualTo(3);
            assertThat(conversation.unreadFor(buyer)).isEqualTo(1);
        }

        @Test
        void onlyParticipantsCanWrite() {
            assertThatThrownBy(() -> say(UUID.randomUUID(), "Hi")).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Reading {

        @Test
        void movesForwardButNeverBackOrPastTheEnd() {
            say(buyer, "One");
            say(buyer, "Two");
            say(buyer, "Three");

            assertThat(conversation.markRead(seller, 2, 1)).isTrue();
            assertThat(conversation.readSeqOf(seller)).isEqualTo(2);
            assertThat(conversation.unreadFor(seller)).isEqualTo(1);

            assertThat(conversation.markRead(seller, 1, 2)).isFalse();
            assertThat(conversation.readSeqOf(seller)).isEqualTo(2);

            assertThat(conversation.markRead(seller, 99, 0)).isTrue();
            assertThat(conversation.readSeqOf(seller)).isEqualTo(3);
        }
    }

    @Nested
    class Names {

        @Test
        void eachSideSeesTheOther() {
            assertThat(conversation.otherPartyName(buyer)).isEqualTo("Kamal");
            assertThat(conversation.otherPartyName(seller)).isEqualTo("Nimal");
        }

        @Test
        void dealerConversationsKeepTheStoreName() {
            Conversation dealer = new Conversation(new Conversation.AdSnapshot(UUID.randomUUID(), "t", "s", null, null, null),
                    buyer, "Nimal", seller, "Lanka Auto Traders", UUID.randomUUID(), T0);

            dealer.renameParticipant(seller, "Kamal Perera");
            dealer.renameParticipant(buyer, "Nimal Silva");

            assertThat(dealer.otherPartyName(buyer)).isEqualTo("Lanka Auto Traders");
            assertThat(dealer.otherPartyName(seller)).isEqualTo("Nimal Silva");
        }
    }
}
