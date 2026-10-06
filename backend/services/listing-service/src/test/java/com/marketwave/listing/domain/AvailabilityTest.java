package com.marketwave.listing.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvailabilityTest {

    private static final YearMonth NOW = YearMonth.now();

    private static AdContent withAvailability(Availability availability) {
        AdContent aqua = Ads.aqua();
        return new AdContent(aqua.title(), aqua.description(), aqua.categoryId(), aqua.brandId(), aqua.modelId(),
                aqua.bodyTypeId(), aqua.manufactureYear(), aqua.registrationYear(), aqua.mileageKm(), aqua.fuelType(),
                aqua.transmission(), aqua.condition(), aqua.engineCc(), aqua.color(), aqua.features(), aqua.price(),
                aqua.currency(), aqua.negotiable(), aqua.country(), aqua.city(), aqua.latitude(), aqua.longitude(),
                aqua.contactPhone(), aqua.showPhone(), availability);
    }

    @Test
    void anAdIsInStockUnlessSaidOtherwise() {
        assertThat(Ads.aqua().availability()).isEqualTo(Availability.IN_STOCK);
        assertThat(Availability.of(null, NOW, "JP")).isEqualTo(Availability.IN_STOCK);
    }

    @Test
    void inStockDropsAnyArrivalOrOrigin() {
        Availability inStock = Availability.of(Availability.Type.IN_STOCK, NOW, "JP");

        assertThat(inStock.expectedArrival()).isNull();
        assertThat(inStock.originCountry()).isNull();
    }

    @Nested
    class PreOrder {

        @Test
        void needsAnArrivalMonthAndAnOrigin() {
            assertThatThrownBy(() -> Availability.of(Availability.Type.PRE_ORDER, null, "JP"))
                    .isInstanceOf(BadRequestException.class).hasMessageContaining("which month");
            assertThatThrownBy(() -> Availability.of(Availability.Type.PRE_ORDER, NOW.plusMonths(2), " "))
                    .isInstanceOf(BadRequestException.class).hasMessageContaining("which country");
        }

        @Test
        void originIsAnUppercaseCountryCode() {
            assertThat(Availability.of(Availability.Type.PRE_ORDER, NOW.plusMonths(2), " jp ").originCountry()).isEqualTo("JP");
            assertThatThrownBy(() -> Availability.of(Availability.Type.PRE_ORDER, NOW.plusMonths(2), "Japan"))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void aSellerCanPickAMonthWithinTheNextTwoYears() {
            assertThat(withAvailability(Availability.of(Availability.Type.PRE_ORDER, NOW.plusMonths(24), "JP"))
                    .availability().preOrder()).isTrue();
            assertThatThrownBy(() -> withAvailability(Availability.of(Availability.Type.PRE_ORDER, NOW.plusMonths(25), "JP")))
                    .isInstanceOf(BadRequestException.class).hasMessageContaining("two years");
        }

        @Test
        void aLateShipmentCanStayListedForAYear() {
            assertThat(withAvailability(Availability.of(Availability.Type.PRE_ORDER, NOW.minusMonths(12), "JP"))
                    .availability().expectedArrival()).isEqualTo(NOW.minusMonths(12));
            assertThatThrownBy(() -> withAvailability(Availability.of(Availability.Type.PRE_ORDER, NOW.minusMonths(13), "JP")))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void onlyAStoreCanListOne() {
            AdContent preOrder = withAvailability(Availability.of(Availability.Type.PRE_ORDER, NOW.plusMonths(3), "JP"));

            assertThatThrownBy(() -> VehicleAd.draft(UUID.randomUUID(), null, preOrder))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Only dealers");

            VehicleAd dealerAd = VehicleAd.draft(UUID.randomUUID(), UUID.randomUUID(), preOrder);
            assertThat(dealerAd.getAvailability()).isEqualTo(Availability.of(Availability.Type.PRE_ORDER, NOW.plusMonths(3), "JP"));
        }

        @Test
        void becomingInStockClearsTheArrival() {
            VehicleAd dealerAd = VehicleAd.draft(UUID.randomUUID(), UUID.randomUUID(),
                    withAvailability(Availability.of(Availability.Type.PRE_ORDER, NOW.plusMonths(3), "JP")));

            dealerAd.update(Ads.aqua());

            assertThat(dealerAd.getAvailability()).isEqualTo(Availability.IN_STOCK);
        }
    }
}
