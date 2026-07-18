package com.marketwave.commerce;

import com.marketwave.commerce.application.AuctionService;
import com.marketwave.commerce.infrastructure.messaging.ListingCopyConsumer;
import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Auctions against real Postgres: listings arrive as events, bids through the API, the closer run by hand. */
@IntegrationTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class AuctionFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ListingCopyConsumer listings;
    @Autowired
    private AuctionService auctions;
    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID seller = UUID.randomUUID();
    private final UUID nimal = UUID.randomUUID();
    private final UUID sunil = UUID.randomUUID();

    private static RequestPostProcessor user(UUID id, String name) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", name)
                        .claim("roles", List.of("BUYER", "SELLER")).claim("email_verified", true))
                .authorities(List.<GrantedAuthority>of(new SimpleGrantedAuthority("ROLE_BUYER"), new SimpleGrantedAuthority("ROLE_SELLER")));
    }

    private void event(String type, UUID adId, Map<String, Object> payload) {
        listings.handle(json.writeValueAsString(Map.of("eventId", UUID.randomUUID(), "eventType", type,
                "aggregateType", "listing", "aggregateId", adId.toString(), "occurredAt", Instant.now().toString(),
                "payload", payload)));
    }

    /** A live ad of the seller's, as listing-service would announce it. */
    private UUID liveAd() {
        UUID adId = UUID.randomUUID();
        Map<String, Object> listing = new HashMap<>(Map.of("adId", adId, "ownerId", seller, "title", "Toyota Aqua 2017",
                "slug", "toyota-aqua-" + adId.toString().substring(0, 6), "price", 6750000, "currency", "LKR"));
        event("ListingPublished", adId, Map.of("adId", adId, "cause", "APPROVED", "listing", listing));
        return adId;
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private ResultActions start(UUID who, UUID adId, String reserve) throws Exception {
        return mvc.perform(post("/api/v1/auctions").with(user(who, "Kamal")).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"adId":"%s","startPrice":1000000,%s"minIncrement":50000,"durationMinutes":60}
                        """.formatted(adId, reserve == null ? "" : "\"reservePrice\":" + reserve + ",")));
    }

    private ResultActions bid(UUID who, String name, String auctionId, long amount, UUID clientBidId) throws Exception {
        return mvc.perform(post("/api/v1/auctions/" + auctionId + "/bids").with(user(who, name))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":%d,\"clientBidId\":\"%s\"}".formatted(amount, clientBidId)));
    }

    private List<String> events(String auctionId) {
        return jdbc.sql("SELECT event_type FROM outbox_events WHERE aggregate_id = :id ORDER BY id")
                .param("id", auctionId).query(String.class).list();
    }

    @Test
    void sellersAuctionTheirLiveAdsAndBuyersOutbidEachOther() throws Exception {
        UUID adId = liveAd();
        start(UUID.randomUUID(), adId, null).andExpect(status().isForbidden());
        start(seller, UUID.randomUUID(), null).andExpect(status().isNotFound());
        String auctionId = body(start(seller, adId, "1200000").andExpect(status().isCreated())
                .andExpect(jsonPath("$.phase").value("LIVE"))
                .andExpect(jsonPath("$.minimumBid").value(1000000))
                .andExpect(jsonPath("$.youSell").value(true))).get("id").asString();
        start(seller, adId, null).andExpect(status().isConflict());

        UUID firstBid = UUID.randomUUID();
        bid(nimal, "Nimal Perera", auctionId, 1_000_000, firstBid).andExpect(status().isCreated())
                .andExpect(jsonPath("$.auction.youLead").value(true));
        bid(nimal, "Nimal Perera", auctionId, 1_000_000, firstBid).andExpect(status().isOk());
        bid(nimal, "Nimal Perera", auctionId, 1_100_000, UUID.randomUUID()).andExpect(jsonPath("$.code").value("ALREADY_LEADING"));
        bid(sunil, "Sunil Silva", auctionId, 1_020_000, UUID.randomUUID()).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BID_TOO_LOW"))
                .andExpect(jsonPath("$.minimumBid").value(1050000));
        bid(sunil, "Sunil Silva", auctionId, 1_050_000, UUID.randomUUID()).andExpect(status().isCreated());
        bid(seller, "Kamal", auctionId, 1_200_000, UUID.randomUUID()).andExpect(status().isForbidden());

        // Anyone can watch: names shortened, the reserve kept secret (only whether it is met).
        mvc.perform(get("/api/v1/auctions/" + auctionId))
                .andExpect(jsonPath("$.currentPrice").value(1050000))
                .andExpect(jsonPath("$.bidCount").value(2))
                .andExpect(jsonPath("$.leader").value("S***l"))
                .andExpect(jsonPath("$.hasReserve").value(true))
                .andExpect(jsonPath("$.reserveMet").value(false))
                .andExpect(jsonPath("$.reservePrice").doesNotExist())
                .andExpect(jsonPath("$.bids[0].bidder").value("S***l"))
                .andExpect(jsonPath("$.bids[1].amount").value(1000000));
        mvc.perform(get("/api/v1/auctions/by-ad/" + adId).with(user(nimal, "Nimal Perera")))
                .andExpect(jsonPath("$.bids[1].bidder").value("You"));

        // The outbid bidder is the one notification-service will tell.
        assertThat(events(auctionId)).containsExactly("BidPlaced", "BidPlaced");
        assertThat(jdbc.sql("SELECT payload ->> 'previousLeaderId' FROM outbox_events WHERE aggregate_id = :id ORDER BY id DESC LIMIT 1")
                .param("id", auctionId).query(String.class).single()).isEqualTo(nimal.toString());

        // Time runs out under the reserve: not sold.
        jdbc.sql("UPDATE auctions SET starts_at = now() - interval '1 hour', ends_at = now() - interval '1 second' WHERE id = :id").param("id", UUID.fromString(auctionId)).update();
        assertThat(auctions.closeDue()).isGreaterThanOrEqualTo(1);
        mvc.perform(get("/api/v1/auctions/" + auctionId))
                .andExpect(jsonPath("$.phase").value("ENDED"))
                .andExpect(jsonPath("$.outcome").value("RESERVE_NOT_MET"));
        assertThat(events(auctionId)).endsWith("AuctionEnded");
        bid(nimal, "Nimal Perera", auctionId, 1_300_000, UUID.randomUUID()).andExpect(jsonPath("$.code").value("AUCTION_NOT_LIVE"));
    }

    @Test
    void twoBidsAtTheSamePriceCannotBothWin() throws Exception {
        String auctionId = body(start(seller, liveAd(), null)).get("id").asString();
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> runs = new ArrayList<>();
            for (UUID bidder : List.of(nimal, sunil)) {
                runs.add(pool.submit(() -> {
                    start.await();
                    return bid(bidder, "Bidder", auctionId, 1_000_000, UUID.randomUUID()).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> run : runs) {
                statuses.add(run.get());
            }
        }
        // The loser was retried against the new price, where 1,000,000 is no longer enough.
        assertThat(statuses).containsExactlyInAnyOrder(201, 422);
        mvc.perform(get("/api/v1/auctions/" + auctionId)).andExpect(jsonPath("$.bidCount").value(1));
    }

    @Test
    void aLastMinuteBidExtendsTheAuctionAndTheHighestBidWins() throws Exception {
        String auctionId = body(start(seller, liveAd(), null)).get("id").asString();
        jdbc.sql("UPDATE auctions SET ends_at = now() + interval '30 seconds' WHERE id = :id").param("id", UUID.fromString(auctionId)).update();

        JsonNode placed = body(bid(nimal, "Nimal Perera", auctionId, 1_000_000, UUID.randomUUID()).andExpect(status().isCreated()));
        Instant endsAt = Instant.parse(placed.at("/auction/endsAt").asString());
        assertThat(endsAt).isAfter(Instant.now().plus(Duration.ofSeconds(100)));

        jdbc.sql("UPDATE auctions SET starts_at = now() - interval '1 hour', ends_at = now() - interval '1 second' WHERE id = :id").param("id", UUID.fromString(auctionId)).update();
        auctions.closeDue();
        mvc.perform(get("/api/v1/auctions/" + auctionId)).andExpect(jsonPath("$.outcome").value("SOLD"));
        assertThat(jdbc.sql("SELECT payload ->> 'winnerId' FROM outbox_events WHERE aggregate_id = :id AND event_type = 'AuctionEnded'")
                .param("id", auctionId).query(String.class).single()).isEqualTo(nimal.toString());
    }

    @Test
    void bidsStopWhenTheAdIsNoLongerForSale() throws Exception {
        UUID adId = liveAd();
        String auctionId = body(start(seller, adId, null)).get("id").asString();
        event("ListingUnpublished", adId, Map.of("adId", adId, "status", "SOLD", "reason", "SOLD"));

        bid(nimal, "Nimal Perera", auctionId, 1_000_000, UUID.randomUUID()).andExpect(jsonPath("$.code").value("AD_NOT_AVAILABLE"));
        mvc.perform(get("/api/v1/auctions")).andExpect(status().isOk());
    }
}
