package com.marketwave.commerce.domain;

import com.marketwave.commerce.domain.PreorderStatus.Party;
import com.marketwave.commons.core.error.BusinessRuleException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PreorderTest {

    private final UUID seller = UUID.randomUUID();
    private final UUID buyer = UUID.randomUUID();

    private Preorder preorder() {
        return new Preorder(new Preorder.Request(UUID.randomUUID(), seller, "Toyota Aqua 2017", "toyota-aqua", null, buyer,
                "Nimal", " 077 123 4567 ", "  ", new BigDecimal("6500000"), "LKR", "key-12345678"));
    }

    @Nested
    class Rules {

        @ParameterizedTest(name = "{2} may move {0} to {1}: {3}")
        @CsvSource({
                "NEW, CONTACTED, SELLER, true",
                "NEW, ACCEPTED, SELLER, true",
                "NEW, REJECTED, SELLER, true",
                "CONTACTED, ACCEPTED, SELLER, true",
                "CONTACTED, REJECTED, SELLER, true",
                "CONTACTED, NEW, SELLER, false",
                "ACCEPTED, REJECTED, SELLER, false",
                "REJECTED, ACCEPTED, SELLER, false",
                "NEW, CANCELLED, SELLER, false",
                "NEW, CANCELLED, BUYER, true",
                "CONTACTED, CANCELLED, BUYER, true",
                "ACCEPTED, CANCELLED, BUYER, true",
                "REJECTED, CANCELLED, BUYER, false",
                "NEW, ACCEPTED, BUYER, false",
                "CANCELLED, NEW, BUYER, false",
        })
        void onlyListedMovesAreAllowed(PreorderStatus from, PreorderStatus to, Party by, boolean allowed) {
            assertThat(from.canMoveTo(to, by)).isEqualTo(allowed);
        }

        @Test
        void openMeansStillBeingWorkedOn() {
            assertThat(PreorderStatus.ACCEPTED.isOpen()).isTrue();
            assertThat(PreorderStatus.REJECTED.isOpen()).isFalse();
            assertThat(PreorderStatus.CANCELLED.isOpen()).isFalse();
        }
    }

    @Nested
    class Lifecycle {

        @Test
        void startsNewWithTidiedInput() {
            Preorder preorder = preorder();
            assertThat(preorder.getStatus()).isEqualTo(PreorderStatus.NEW);
            assertThat(preorder.getPhone()).isEqualTo("077 123 4567");
            assertThat(preorder.getMessage()).isNull();
        }

        @Test
        void sellersCannotReserveTheirOwnVehicle() {
            assertThatThrownBy(() -> new Preorder(new Preorder.Request(UUID.randomUUID(), seller, "Aqua", "aqua", null, seller,
                    "Kamal", "0771234567", null, null, "LKR", "key-12345678")))
                    .isInstanceOfSatisfying(BusinessRuleException.class, e -> assertThat(e.code()).isEqualTo("OWN_AD"));
        }

        @Test
        void theSellerWorksItThroughAndTheBuyerCanStillCancel() {
            Preorder preorder = preorder();
            assertThat(preorder.moveTo(PreorderStatus.CONTACTED, seller)).isTrue();
            assertThat(preorder.moveTo(PreorderStatus.CONTACTED, seller)).isFalse();
            assertThat(preorder.moveTo(PreorderStatus.ACCEPTED, seller)).isTrue();
            assertThat(preorder.moveTo(PreorderStatus.CANCELLED, buyer)).isTrue();
            assertThat(preorder.getStatus()).isEqualTo(PreorderStatus.CANCELLED);
        }

        @Test
        void refusesMovesTheRulesDoNotAllow() {
            Preorder preorder = preorder();
            assertThatThrownBy(() -> preorder.moveTo(PreorderStatus.ACCEPTED, buyer))
                    .isInstanceOfSatisfying(BusinessRuleException.class,
                            e -> assertThat(e.code()).isEqualTo("INVALID_PREORDER_TRANSITION"));
            preorder.moveTo(PreorderStatus.REJECTED, seller);
            assertThatThrownBy(() -> preorder.moveTo(PreorderStatus.ACCEPTED, seller)).isInstanceOf(BusinessRuleException.class);
        }

        @Test
        void knowsWhoIsOnTheOtherSide() {
            Preorder preorder = preorder();
            assertThat(preorder.otherParty(buyer)).isEqualTo(seller);
            assertThat(preorder.otherParty(seller)).isEqualTo(buyer);
            assertThat(preorder.involves(UUID.randomUUID())).isFalse();
        }
    }
}
