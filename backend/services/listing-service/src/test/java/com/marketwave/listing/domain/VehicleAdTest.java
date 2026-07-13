package com.marketwave.listing.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.listing.domain.moderation.Finding;
import com.marketwave.listing.domain.moderation.ModerationReport;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VehicleAdTest {

    private final Instant now = Instant.parse("2026-06-06T08:00:00Z");
    private final Duration lifetime = Duration.ofDays(60);

    @Test
    void newDraftHasStableSlugAndNormalizedFields() {
        VehicleAd ad = Ads.draft();

        assertThat(ad.getStatus()).isEqualTo(AdStatus.DRAFT);
        assertThat(ad.getSlug()).startsWith("toyota-aqua-2017-low-mileage-");
        assertThat(ad.getFeatures()).containsExactly("air_conditioning", "reverse_camera");

        ad.update(new AdContent("Renamed", null, 1, 1, 1, null, 2017, null, null, null, null,
                VehicleCondition.USED, null, null, List.of(), BigDecimal.TEN, "lkr", false, "lk", " Kandy ",
                null, null, null, false));
        assertThat(ad.getSlug()).startsWith("toyota-aqua-2017");
        assertThat(ad.getCurrency()).isEqualTo("LKR");
        assertThat(ad.getCity()).isEqualTo("Kandy");
    }

    @Nested
    class Submission {

        @Test
        void needsAtLeastOneReadyPhoto() {
            VehicleAd ad = Ads.draft();
            ad.addMedia(MediaView.FRONT, "image/jpeg", 10, 20); // not processed yet

            assertThatThrownBy(() -> ad.submit(ModerationReport.clean(), now))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasFieldOrPropertyWithValue("code", "PHOTOS_REQUIRED");
        }

        @Test
        void blockingFindingRejectsImmediately() {
            VehicleAd ad = Ads.draftWithPhoto();

            ad.submit(new ModerationReport(List.of(Finding.block("PROHIBITED_CONTENT", "Not allowed."))), now);

            assertThat(ad.getStatus()).isEqualTo(AdStatus.REJECTED);
            assertThat(ad.getRejectionReason()).isEqualTo("Not allowed.");
        }

        @Test
        void cleanSubmissionWaitsForASlotThenGoesLive() {
            VehicleAd ad = Ads.draftWithPhoto();

            ad.submit(ModerationReport.clean(), now);
            assertThat(ad.getStatus()).isEqualTo(AdStatus.SUBMITTED);

            ad.slotGranted(true, now, lifetime);
            assertThat(ad.getStatus()).isEqualTo(AdStatus.ACTIVE);
            assertThat(ad.getPublishedAt()).isEqualTo(now);
            assertThat(ad.getExpiresAt()).isEqualTo(now.plus(lifetime));
        }

        @Test
        void flaggedSubmissionGoesToReviewAndKeepsTheFlags() {
            VehicleAd ad = Ads.draftWithPhoto();
            ad.submit(new ModerationReport(List.of(Finding.flag("NEW_SELLER", "Reviewed."))), now);

            ad.slotGranted(false, now, lifetime);

            assertThat(ad.getStatus()).isEqualTo(AdStatus.PENDING_REVIEW);
            assertThat(ad.getModerationFlags()).containsExactly("NEW_SELLER");
        }

        @Test
        void noSlotMeansPaymentRequired() {
            VehicleAd ad = Ads.draftWithPhoto();
            ad.submit(ModerationReport.clean(), now);

            ad.slotDenied();

            assertThat(ad.getStatus()).isEqualTo(AdStatus.PAYMENT_REQUIRED);
        }

        @Test
        void aSlotPaidForLaterSendsItOnAsIs() {
            VehicleAd ad = Ads.draftWithPhoto();
            ad.submit(ModerationReport.clean(), now);
            ad.slotDenied();

            ad.slotPaidFor(now.plusSeconds(60));
            ad.slotGranted(false, now.plusSeconds(60), lifetime);

            assertThat(ad.getStatus()).isEqualTo(AdStatus.PENDING_REVIEW);
        }
    }

    @Nested
    class AfterPublishing {

        private VehicleAd live() {
            VehicleAd ad = Ads.draftWithPhoto();
            ad.submit(ModerationReport.clean(), now);
            ad.slotGranted(true, now, lifetime);
            return ad;
        }

        @Test
        void soldAdsCannotBeEdited() {
            VehicleAd ad = live();
            ad.markSold(now);

            assertThatThrownBy(() -> ad.update(Ads.aqua())).hasFieldOrPropertyWithValue("code", "AD_NOT_EDITABLE");
        }

        @Test
        void pausedAdCanComeBackOnlyBeforeItExpires() {
            VehicleAd ad = live();
            ad.pause(false);

            ad.reactivate(now.plus(Duration.ofDays(10)));
            assertThat(ad.getStatus()).isEqualTo(AdStatus.ACTIVE);

            ad.pause(false);
            assertThatThrownBy(() -> ad.reactivate(now.plus(Duration.ofDays(61))))
                    .hasFieldOrPropertyWithValue("code", "AD_EXPIRED");
        }

        @Test
        void invalidTransitionNamesBothStates() {
            VehicleAd ad = live();
            ad.markSold(now);

            assertThatThrownBy(() -> ad.reactivate(now))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("SOLD")
                    .hasMessageContaining("ACTIVE");
        }
    }

    @Nested
    class Photos {

        @Test
        void objectKeyIsScopedToTheAdAndPhoto() {
            VehicleAd ad = Ads.draft();

            AdMedia photo = ad.addMedia(MediaView.LEFT, "image/webp", 500, 20);

            assertThat(photo.getObjectKey()).isEqualTo("ads/" + ad.getId() + "/" + photo.getId() + "/original.webp");
            assertThat(photo.keyPrefix()).isEqualTo("ads/" + ad.getId() + "/" + photo.getId() + "/");
        }

        @Test
        void rejectsUnsupportedTypesAndTooManyPhotos() {
            VehicleAd ad = Ads.draft();

            assertThatThrownBy(() -> ad.addMedia(MediaView.FRONT, "image/gif", 10, 20))
                    .hasFieldOrPropertyWithValue("code", "UNSUPPORTED_IMAGE_TYPE");
            ad.addMedia(MediaView.FRONT, "image/jpeg", 10, 2);
            ad.addMedia(MediaView.BACK, "image/jpeg", 10, 2);
            assertThatThrownBy(() -> ad.addMedia(MediaView.LEFT, "image/jpeg", 10, 2))
                    .hasFieldOrPropertyWithValue("code", "TOO_MANY_PHOTOS");
        }

        @Test
        void reorderMovesTheCoverPhoto() {
            VehicleAd ad = Ads.draft();
            AdMedia first = Ads.addReadyPhoto(ad);
            AdMedia second = Ads.addReadyPhoto(ad);

            ad.reorderMedia(List.of(second.getId(), first.getId()));

            assertThat(ad.coverPhoto()).contains(second);
            assertThatThrownBy(() -> ad.reorderMedia(List.of(second.getId())))
                    .hasFieldOrPropertyWithValue("code", "INVALID_PHOTO_ORDER");
        }

        @Test
        void removingAPhotoRenumbersTheRest() {
            VehicleAd ad = Ads.draft();
            AdMedia first = Ads.addReadyPhoto(ad);
            AdMedia second = Ads.addReadyPhoto(ad);

            ad.removeMedia(first.getId());

            assertThat(second.getSortOrder()).isZero();
            assertThatThrownBy(() -> ad.media(UUID.randomUUID())).hasMessageContaining("not found");
        }
    }

    @Nested
    class ContentRules {

        @Test
        void brandNewVehicleCannotHaveHighMileage() {
            assertThatThrownBy(() -> new AdContent("New Aqua", null, 1, 1, 1, null, 2026, null, 5_000, null, null,
                    VehicleCondition.BRAND_NEW, null, null, null, BigDecimal.TEN, "LKR", false, "LK", "Colombo",
                    null, null, null, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("brand-new");
        }

        @Test
        void coordinatesComeInPairs() {
            assertThatThrownBy(() -> new AdContent("Aqua", null, 1, 1, 1, null, 2017, null, null, null, null,
                    VehicleCondition.USED, null, null, null, BigDecimal.TEN, "LKR", false, "LK", "Colombo",
                    new BigDecimal("6.9"), null, null, false))
                    .hasMessageContaining("latitude and longitude");
        }

        @Test
        void showingAPhoneNeedsAPhone() {
            assertThatThrownBy(() -> new AdContent("Aqua", null, 1, 1, 1, null, 2017, null, null, null, null,
                    VehicleCondition.USED, null, null, null, BigDecimal.TEN, "LKR", false, "LK", "Colombo",
                    null, null, " ", true))
                    .hasMessageContaining("phone");
        }
    }
}
