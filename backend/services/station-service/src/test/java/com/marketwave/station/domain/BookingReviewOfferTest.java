package com.marketwave.station.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingReviewOfferTest {

    private static final Instant NOW = StationTest.NOW;

    private Booking booking(Instant startsAt) {
        return new Booking(new Booking.Request(UUID.randomUUID(), UUID.randomUUID(), "Nimal Perera", "nimal@example.com",
                " 077 123 4567 ", null, startsAt, "  ", "key-12345678"));
    }

    @Test
    void anOwnerAnswersARequestOnceAndTheCustomerCancelsBeforeItStarts() {
        Booking booking = booking(NOW.plus(Duration.ofHours(3)));
        assertThat(booking.getStatus()).isEqualTo(Booking.Status.REQUESTED);
        assertThat(booking.getCustomerPhone()).isEqualTo("077 123 4567");
        assertThat(booking.getNote()).isNull();

        booking.accept(" See you at ten ");
        assertThat(booking.getOwnerMessage()).isEqualTo("See you at ten");
        assertThatThrownBy(() -> booking.decline(null)).isInstanceOf(BusinessRuleException.class);

        booking.cancel(NOW);
        assertThat(booking.getStatus()).isEqualTo(Booking.Status.CANCELLED);
        assertThat(booking.isOpen()).isFalse();
    }

    @Test
    void aBookingCantBeCancelledOnceItHasStarted() {
        Booking booking = booking(NOW.minusSeconds(60));
        assertThatThrownBy(() -> booking.cancel(NOW)).hasMessageContaining("already started");
    }

    @Test
    void reviewsGiveOneToFiveStarsAndTheOwnerReplies() {
        Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), " ", 5, "  Quick and honest  ");
        assertThat(review.getAuthorName()).isEqualTo("A customer");
        assertThat(review.getComment()).isEqualTo("Quick and honest");
        assertThatThrownBy(() -> review.edit(6, null)).isInstanceOf(BadRequestException.class);

        review.reply("Thank you!", NOW);
        assertThat(review.getRepliedAt()).isEqualTo(NOW);
        review.reply("", NOW);
        assertThat(review.getReply()).isNull();
    }

    @Test
    void anOfferRunsBetweenItsDates() {
        LocalDate today = LocalDate.of(2026, 10, 27);
        Offer offer = new Offer(UUID.randomUUID(), new Offer.Details("Full service", null, "Rs 9,900", null,
                today, today.plusDays(30)), today);

        assertThat(offer.isActiveOn(today)).isTrue();
        assertThat(offer.isActiveOn(today.plusDays(31))).isFalse();
        assertThatThrownBy(() -> new Offer(UUID.randomUUID(), new Offer.Details("Old", null, null, null,
                today.minusDays(10), today.minusDays(1)), today)).hasMessageContaining("endsOn");
    }
}
