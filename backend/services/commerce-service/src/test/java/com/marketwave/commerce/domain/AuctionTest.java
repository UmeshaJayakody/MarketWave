package com.marketwave.commerce.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ForbiddenException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuctionTest {

    private static final Instant NOW = Instant.parse("2026-07-11T08:00:00Z");
    private static final Auction.Listing AD = new Auction.Listing(UUID.randomUUID(), "Toyota Aqua 2017", "toyota-aqua", null, "LKR");

    private final UUID seller = UUID.randomUUID();
    private final UUID nimal = UUID.randomUUID();
    private final UUID sunil = UUID.randomUUID();

    private Auction auction(String reserve, Instant startsAt, Duration length) {
        return new Auction(AD, seller, new BigDecimal("1000000"), reserve == null ? null : new BigDecimal(reserve),
                new BigDecimal("50000"), startsAt, startsAt.plus(length), NOW);
    }

    private Auction live(String reserve) {
        return auction(reserve, NOW, Duration.ofHours(1));
    }

    private static BigDecimal rs(String amount) {
        return new BigDecimal(amount);
    }

    @Nested
    class Bidding {

        @Test
        void opensAtTheStartPriceThenRisesByTheIncrement() {
            Auction auction = live(null);
            assertThat(auction.minimumBid()).isEqualByComparingTo("1000000");

            auction.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), NOW);
            assertThat(auction.minimumBid()).isEqualByComparingTo("1050000");
            assertThat(auction.getLeaderId()).isEqualTo(nimal);
            assertThat(auction.getBidCount()).isEqualTo(1);
        }

        @Test
        void refusesBidsBelowTheMinimumAndSaysWhatItIs() {
            Auction auction = live(null);
            auction.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), NOW);

            assertThatThrownBy(() -> auction.placeBid(sunil, "Sunil", rs("1020000"), UUID.randomUUID(), NOW))
                    .isInstanceOfSatisfying(BusinessRuleException.class, e -> {
                        assertThat(e.code()).isEqualTo("BID_TOO_LOW");
                        assertThat(e.details()).containsEntry("minimumBid", rs("1050000"));
                    });
        }

        @Test
        void sellersCannotBidAndLeadersCannotOutbidThemselves() {
            Auction auction = live(null);
            assertThatThrownBy(() -> auction.placeBid(seller, "Kamal", rs("1000000"), UUID.randomUUID(), NOW))
                    .isInstanceOf(ForbiddenException.class);
            auction.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), NOW);
            assertThatThrownBy(() -> auction.placeBid(nimal, "Nimal", rs("1100000"), UUID.randomUUID(), NOW))
                    .hasMessageContaining("already have the highest bid");
        }

        @Test
        void onlyWhileLive() {
            Auction upcoming = auction(null, NOW.plus(Duration.ofHours(1)), Duration.ofHours(1));
            assertThat(upcoming.phase(NOW)).isEqualTo(Auction.Phase.UPCOMING);
            assertThatThrownBy(() -> upcoming.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), NOW))
                    .hasMessage("Bidding has not started yet");

            Auction auction = live(null);
            Instant afterEnd = NOW.plus(Duration.ofHours(2));
            assertThat(auction.phase(afterEnd)).isEqualTo(Auction.Phase.ENDED);
            assertThatThrownBy(() -> auction.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), afterEnd))
                    .hasMessage("Bidding has ended");
        }

        @Test
        void aLastMinuteBidPushesTheEndBack() {
            Auction auction = live(null);
            Instant lastMinute = auction.getEndsAt().minusSeconds(30);

            auction.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), lastMinute);

            assertThat(auction.getEndsAt()).isEqualTo(lastMinute.plus(Auction.ANTI_SNIPING));
        }

        @Test
        void anEarlyBidLeavesTheEndAlone() {
            Auction auction = live(null);
            Instant end = auction.getEndsAt();
            auction.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), NOW);
            assertThat(auction.getEndsAt()).isEqualTo(end);
        }
    }

    @Nested
    class Closing {

        private final Instant later = NOW.plus(Duration.ofHours(2));

        @Test
        void soldToTheHighestBidderWhenTheReserveIsMet() {
            Auction auction = live("1050000");
            auction.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), NOW);
            auction.placeBid(sunil, "Sunil", rs("1050000"), UUID.randomUUID(), NOW);

            assertThat(auction.close(later)).isTrue();
            assertThat(auction.getOutcome()).isEqualTo(Auction.Outcome.SOLD);
            assertThat(auction.winnerId()).isEqualTo(sunil);
            assertThat(auction.close(later)).as("closes once").isFalse();
        }

        @Test
        void notSoldBelowTheReserveOrWithoutBids() {
            Auction underReserve = live("2000000");
            underReserve.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), NOW);
            underReserve.close(later);
            assertThat(underReserve.getOutcome()).isEqualTo(Auction.Outcome.RESERVE_NOT_MET);
            assertThat(underReserve.winnerId()).isNull();

            Auction quiet = live(null);
            quiet.close(later);
            assertThat(quiet.getOutcome()).isEqualTo(Auction.Outcome.NO_BIDS);
        }

        @Test
        void notBeforeItsTime() {
            assertThat(live(null).close(NOW.plusSeconds(60))).isFalse();
        }

        @Test
        void sellersMayCancelOnlyBeforeTheFirstBid() {
            Auction auction = live(null);
            assertThatThrownBy(() -> auction.cancel(nimal, NOW)).isInstanceOf(ForbiddenException.class);
            auction.placeBid(nimal, "Nimal", rs("1000000"), UUID.randomUUID(), NOW);
            assertThatThrownBy(() -> auction.cancel(seller, NOW)).hasMessageContaining("before the first bid");

            Auction quiet = live(null);
            quiet.cancel(seller, NOW);
            assertThat(quiet.phase(NOW)).isEqualTo(Auction.Phase.CANCELLED);
        }
    }

    @Test
    void sensibleTermsOnly() {
        assertThatThrownBy(() -> auction(null, NOW, Duration.ofMinutes(2))).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> auction(null, NOW, Duration.ofDays(30))).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> auction("500000", NOW, Duration.ofHours(1))).hasMessageContaining("reserve");
        assertThatThrownBy(() -> auction(null, NOW.minus(Duration.ofHours(1)), Duration.ofHours(2)))
                .hasMessageContaining("past");
    }
}
