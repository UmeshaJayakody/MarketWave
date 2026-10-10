package com.marketwave.commerce.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PreorderTest {

    private static final Instant NOW = Instant.parse("2026-10-06T08:00:00Z");
    private static final LocalDate TODAY = LocalDate.parse("2026-10-06");
    private final UUID dealer = UUID.randomUUID();
    private final UUID buyer = UUID.randomUUID();

    private Preorder registration() {
        return new Preorder(new Preorder.Request(UUID.randomUUID(), dealer, "BYD Atto 3 2026", "byd-atto-3", null, buyer,
                "Nimal", "nimal@example.com", " 077 123 4567 ", " ", "LKR", "registered", "key-12345678", null));
    }

    private static PreorderSetting setting() {
        return new PreorderSetting(UUID.randomUUID(), NOW);
    }

    @Nested
    class Registration {

        @Test
        void startsActiveAtTheFirstStage() {
            Preorder preorder = registration();

            assertThat(preorder.getStatus()).isEqualTo(PreorderStatus.ACTIVE);
            assertThat(preorder.getStageKey()).isEqualTo("registered");
            assertThat(preorder.getPhone()).isEqualTo("077 123 4567");
            assertThat(preorder.getMessage()).isNull();
            assertThat(preorder.partyOf(dealer)).isEqualTo(Preorder.Party.SELLER);
            assertThat(preorder.otherParty(buyer)).isEqualTo(dealer);
        }

        @Test
        void aDealerCantPreOrderTheirOwnVehicle() {
            assertThatThrownBy(() -> new Preorder(new Preorder.Request(UUID.randomUUID(), dealer, "t", "s", null, dealer,
                    "Kamal", null, "0771234567", null, "LKR", "registered", "key-12345678", null)))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("own vehicle");
        }

        @Test
        void theLastStageCompletesItAndMovingBackReopensIt() {
            Preorder preorder = registration();
            PreorderSetting setting = setting();

            assertThat(preorder.moveTo(setting.stage("shipping"), false)).isTrue();
            assertThat(preorder.moveTo(setting.stage("shipping"), false)).isFalse();
            preorder.moveTo(setting.stage("delivered"), setting.isLastStage("delivered"));
            assertThat(preorder.getStatus()).isEqualTo(PreorderStatus.COMPLETED);

            preorder.moveTo(setting.stage("ready"), setting.isLastStage("ready"));
            assertThat(preorder.getStatus()).isEqualTo(PreorderStatus.ACTIVE);
        }

        @Test
        void aDepositNeedsAnAmountAndADayNotInTheFuture() {
            Preorder preorder = registration();

            assertThatThrownBy(() -> preorder.recordDeposit(BigDecimal.ZERO, null, TODAY, TODAY))
                    .isInstanceOf(BadRequestException.class);
            assertThatThrownBy(() -> preorder.recordDeposit(new BigDecimal("500000"), null, TODAY.plusDays(1), TODAY))
                    .isInstanceOf(BadRequestException.class);

            preorder.recordDeposit(new BigDecimal("500000"), " TT-4432 ", TODAY, TODAY);
            assertThat(preorder.getDepositAmount()).isEqualByComparingTo("500000");
            assertThat(preorder.getDepositReference()).isEqualTo("TT-4432");
        }

        @Test
        void onlyAnActiveRegistrationCanBeCancelledOrRemoved() {
            Preorder preorder = registration();
            preorder.cancel(" Bought elsewhere ", NOW);

            assertThat(preorder.getStatus()).isEqualTo(PreorderStatus.CANCELLED);
            assertThat(preorder.getStatus().holdsPlace()).isFalse();
            assertThat(preorder.getClosedReason()).isEqualTo("Bought elsewhere");
            assertThatThrownBy(() -> preorder.remove("Duplicate", NOW)).isInstanceOf(BusinessRuleException.class);
            assertThatThrownBy(() -> preorder.moveTo(setting().stage("shipping"), false))
                    .isInstanceOf(BusinessRuleException.class);
        }
    }

    @Nested
    class Settings {

        @Test
        void startOpenWithTenPlacesAndTheDefaultStages() {
            PreorderSetting setting = setting();

            assertThat(setting.isOpen()).isTrue();
            assertThat(setting.getPlaces()).isEqualTo(10);
            assertThat(setting.firstStage().key()).isEqualTo("registered");
            assertThat(setting.isLastStage("delivered")).isTrue();
            assertThat(setting.takesRegistrations(9)).isTrue();
            assertThat(setting.takesRegistrations(10)).isFalse();
        }

        @Test
        void theDealerRenamesAddsAndReordersStagesWhileKeysStay() {
            PreorderSetting setting = setting();

            setting.change(20, true, " Arriving in March ", List.of(
                    new PreorderSetting.StageInput("registered", "Registered"),
                    new PreorderSetting.StageInput("shipping", "On the ship from Japan"),
                    new PreorderSetting.StageInput(null, "At Colombo port"),
                    new PreorderSetting.StageInput("delivered", "Handed over")), 3, Set.of("registered", "shipping"), NOW);

            assertThat(setting.stages()).extracting(PreorderStage::key)
                    .containsExactly("registered", "shipping", "at-colombo-port", "delivered");
            assertThat(setting.stage("shipping").label()).isEqualTo("On the ship from Japan");
            assertThat(setting.getNote()).isEqualTo("Arriving in March");
            assertThat(setting.getPlaces()).isEqualTo(20);
        }

        @Test
        void aStageSomeoneIsAtCantBeRemoved() {
            PreorderSetting setting = setting();

            assertThatThrownBy(() -> setting.change(10, true, null, List.of(
                    new PreorderSetting.StageInput("registered", "Registered"),
                    new PreorderSetting.StageInput("delivered", "Delivered")), 2, Set.of("registered", "port"), NOW))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("At the port");
        }

        @Test
        void placesCantDropBelowThePeopleRegistered() {
            assertThatThrownBy(() -> setting().change(4, true, null, null, 5, Set.of(), NOW))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("at least 5");
            assertThatThrownBy(() -> setting().change(0, true, null, null, 0, Set.of(), NOW))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void stagesNeedNamesAndAtLeastTwo() {
            assertThatThrownBy(() -> setting().change(10, true, null,
                    List.of(new PreorderSetting.StageInput("registered", "Registered")), 0, Set.of(), NOW))
                    .isInstanceOf(BadRequestException.class);
            assertThatThrownBy(() -> setting().change(10, true, null, List.of(
                    new PreorderSetting.StageInput("registered", " "),
                    new PreorderSetting.StageInput("delivered", "Delivered")), 0, Set.of(), NOW))
                    .isInstanceOf(BadRequestException.class);
            assertThatThrownBy(() -> setting().change(10, true, null, List.of(
                    new PreorderSetting.StageInput("registered", "Registered"),
                    new PreorderSetting.StageInput("made-up", "Delivered")), 0, Set.of(), NOW))
                    .isInstanceOf(BadRequestException.class);
        }
    }
}
