package com.marketwave.notification;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.notification.application.EmailDispatcher;
import com.marketwave.notification.application.port.DealerSites;
import com.marketwave.notification.application.port.EmailSender;
import com.marketwave.notification.infrastructure.messaging.ChatEventsConsumer;
import com.marketwave.notification.infrastructure.messaging.CommerceEventsConsumer;
import com.marketwave.notification.infrastructure.messaging.RentalEventsConsumer;
import com.marketwave.notification.infrastructure.messaging.StationEventsConsumer;
import com.marketwave.notification.infrastructure.messaging.IdentityEventsConsumer;
import com.marketwave.notification.infrastructure.messaging.ListingEventsConsumer;
import com.marketwave.notification.infrastructure.messaging.SearchEventsConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Events from other services in, notifications and emails out, against real Postgres.
 * Envelopes are handed to the consumers exactly as Kafka would deliver them; emails are
 * captured instead of sent.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, NotificationFlowIntegrationTest.CapturedEmails.class})
class NotificationFlowIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class CapturedEmails {
        @Bean
        @Primary
        Outbox outbox() {
            return new Outbox();
        }
    }

    /** Stands in for SMTP. */
    static class Outbox implements EmailSender {
        final List<OutgoingEmail> sent = new CopyOnWriteArrayList<>();

        @Override
        public void send(OutgoingEmail email) {
            sent.add(email);
        }

        List<OutgoingEmail> to(String address) {
            return sent.stream().filter(email -> email.to().equals(address)).toList();
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private IdentityEventsConsumer identity;
    @Autowired
    private ListingEventsConsumer listings;
    @Autowired
    private SearchEventsConsumer searches;
    @Autowired
    private ChatEventsConsumer chats;
    @Autowired
    private CommerceEventsConsumer commerce;
    @Autowired
    private StationEventsConsumer stations;
    @Autowired
    private RentalEventsConsumer rentals;
    @Autowired
    private EmailDispatcher dispatcher;
    @Autowired
    private Outbox outbox;
    @Autowired
    private JdbcClient jdbc;
    @MockitoBean
    private DealerSites dealerSites;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID seller = UUID.randomUUID();
    private final String sellerEmail = "kamal-" + seller + "@example.com";

    @BeforeEach
    void aVerifiedSeller() {
        jdbc.sql("UPDATE email_queue SET status = 'SENT' WHERE status = 'PENDING'").update();
        identity.handle(envelope("UserRegistered", seller, Map.of("userId", seller, "email", sellerEmail,
                "displayName", "Kamal Perera", "emailVerified", true)));
    }

    private String envelope(String type, UUID aggregate, Map<String, Object> payload) {
        return envelope(UUID.randomUUID(), type, aggregate, payload, Instant.now());
    }

    private String envelope(UUID eventId, String type, UUID aggregate, Map<String, Object> payload, Instant at) {
        return json.writeValueAsString(Map.of("eventId", eventId, "eventType", type, "aggregateType", "x",
                "aggregateId", aggregate.toString(), "occurredAt", at.toString(), "payload", payload));
    }

    private static RequestPostProcessor user(UUID id) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", "Test")
                        .claim("roles", List.of("BUYER")).claim("email_verified", true))
                .authorities(new SimpleGrantedAuthority("ROLE_BUYER"));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private Map<String, Object> published(UUID adId, String title, String cause) {
        return Map.of("adId", adId, "cause", cause, "listing", Map.of("adId", adId, "ownerId", seller, "title", title,
                "slug", "toyota-aqua-" + adId.toString().substring(0, 6), "coverImageUrl", "http://media/cover.jpg"));
    }

    @Test
    void sellersHearWhenAModeratorApprovesTheirAdButNotWhenTheyResumeIt() throws Exception {
        UUID adId = UUID.randomUUID();
        String approval = envelope("ListingPublished", adId, published(adId, "Toyota Aqua 2017", "APPROVED"));

        listings.handle(approval);
        listings.handle(approval); // redelivered by Kafka: still one notification
        listings.handle(envelope("ListingPublished", adId, published(adId, "Toyota Aqua 2017", "RESUMED")));

        JsonNode feed = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        assertThat(feed.at("/items").findValuesAsString("type")).containsExactly("AD_LIVE", "WELCOME");
        assertThat(feed.at("/items/0/title").asString()).isEqualTo("Your ad is live: Toyota Aqua 2017");
        assertThat(feed.at("/items/0/link").asString()).startsWith("/ads/toyota-aqua-");
        mvc.perform(get("/api/v1/notifications/unread-count").with(user(seller))).andExpect(jsonPath("$.count").value(2));

        // The hub is told, so the bell updates live.
        assertThat(jdbc.sql("SELECT count(*) FROM outbox_events WHERE event_type = 'NotificationCreated' AND aggregate_id = :id")
                .param("id", seller.toString()).query(Long.class).single()).isEqualTo(2);

        // And the seller gets one email, with an absolute link.
        dispatcher.sendDue();
        assertThat(outbox.to(sellerEmail)).singleElement().satisfies(email -> {
            assertThat(email.subject()).isEqualTo("Your ad is live: Toyota Aqua 2017");
            assertThat(email.actionUrl()).startsWith("http://localhost:3000/ads/toyota-aqua-");
        });
    }

    @Test
    void rejectionsTakedownsAndExpiryTellTheSellerWhy() throws Exception {
        UUID adId = UUID.randomUUID();
        listings.handle(envelope("ListingRejected", adId, Map.of("adId", adId, "ownerId", seller,
                "title", "Toyota Axio", "reason", "The photos show a different car")));
        listings.handle(envelope("ListingRemoved", adId, Map.of("adId", adId, "ownerId", seller, "title", "Toyota Axio",
                "reason", "Reported as a scam", "byModerator", true)));
        listings.handle(envelope("ListingRemoved", adId, Map.of("adId", adId, "ownerId", seller, "title", "Toyota Axio",
                "reason", "OWNER_DELETED", "byModerator", false)));
        listings.handle(envelope("ListingUnpublished", adId, Map.of("adId", adId, "ownerId", seller, "title", "Toyota Axio",
                "status", "EXPIRED", "reason", "EXPIRED")));

        JsonNode feed = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        assertThat(feed.at("/items").findValuesAsString("type"))
                .containsExactly("AD_EXPIRED", "AD_TAKEN_DOWN", "AD_REJECTED", "WELCOME");
        assertThat(feed.at("/items/2/body").asString()).isEqualTo("The photos show a different car");
        assertThat(feed.at("/items/2/link").asString()).isEqualTo("/seller/ads/" + adId);
    }

    @Test
    void savedSearchMatchesArriveOneByOneInTheAppButTogetherByEmail() throws Exception {
        for (String title : List.of("Toyota Aqua 2017", "Toyota Aqua 2015", "Toyota Aqua 2014")) {
            UUID adId = UUID.randomUUID();
            searches.handle(envelope("SavedSearchMatched", UUID.randomUUID(), Map.of("userId", seller,
                    "savedSearchId", UUID.randomUUID(), "searchName", "Toyota Aqua", "adId", adId,
                    "adSlug", "aqua-" + adId, "adTitle", title, "price", 6750000, "currency", "LKR", "city", "Kandy")));
        }

        JsonNode feed = body(mvc.perform(get("/api/v1/notifications?limit=1").with(user(seller))));
        assertThat(feed.at("/items/0/title").asString()).isEqualTo("Toyota Aqua 2014 · Rs 6,750,000");
        assertThat(feed.at("/items/0/body").asString()).isEqualTo("New match for “Toyota Aqua” in Kandy");
        JsonNode next = body(mvc.perform(get("/api/v1/notifications?limit=1&cursor=" + feed.at("/nextCursor").asString())
                .with(user(seller))));
        assertThat(next.at("/items/0/title").asString()).startsWith("Toyota Aqua 2015");

        dispatcher.sendDue();
        assertThat(outbox.to(sellerEmail)).singleElement().satisfies(email -> {
            assertThat(email.subject()).isEqualTo("3 new vehicles match your saved searches");
            assertThat(email.items()).hasSize(3);
        });
    }

    @Test
    void messagesWhileAwayAreEmailedOncePerConversation() {
        UUID conversation = UUID.randomUUID();
        Map<String, Object> away = Map.of("conversationId", conversation, "recipientId", seller, "senderName", "Nimal",
                "adTitle", "Toyota Aqua 2017", "preview", "Is it still available?", "recipientConnected", false);

        chats.handle(envelope("MessageSent", conversation, away));
        chats.handle(envelope("MessageSent", conversation, away));
        UUID other = UUID.randomUUID();
        chats.handle(envelope("MessageSent", other, Map.of("conversationId", other, "recipientId", seller,
                "senderName", "Sunil", "adTitle", "Honda Vezel", "preview", "Hi", "recipientConnected", true)));

        dispatcher.sendDue();
        assertThat(outbox.to(sellerEmail)).singleElement().satisfies(email -> {
            assertThat(email.subject()).isEqualTo("New message from Nimal about Toyota Aqua 2017");
            assertThat(email.actionUrl()).isEqualTo("http://localhost:3000/messages/" + conversation);
        });
        // Messages never go to the bell: chat has its own badge.
        assertThat(jdbc.sql("SELECT count(*) FROM notifications WHERE user_id = :id AND type = 'NEW_MESSAGE'")
                .param("id", seller).query(Long.class).single()).isZero();
    }

    @Test
    void preferencesDecideTheChannels() throws Exception {
        mvc.perform(put("/api/v1/notifications/preferences").with(user(seller)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"category":"LISTINGS","inApp":true,"email":false},
                                 {"category":"SAVED_SEARCHES","inApp":false,"email":true},
                                 {"category":"ACCOUNT","inApp":false,"email":true}]"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.category == 'ACCOUNT')].inApp").value(true))
                .andExpect(jsonPath("$[?(@.category == 'ACCOUNT')].email").value(false))
                .andExpect(jsonPath("$[?(@.category == 'MESSAGES')].emailAdjustable").value(true));

        UUID adId = UUID.randomUUID();
        listings.handle(envelope("ListingRejected", adId, Map.of("adId", adId, "ownerId", seller, "title", "Toyota Axio",
                "reason", "Blurry photos")));
        searches.handle(envelope("SavedSearchMatched", UUID.randomUUID(), Map.of("userId", seller,
                "searchName", "Axio", "adSlug", "axio", "adTitle", "Toyota Axio 2016")));

        JsonNode feed = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        assertThat(feed.at("/items").findValuesAsString("type")).containsExactly("AD_REJECTED", "WELCOME");
        dispatcher.sendDue();
        assertThat(outbox.to(sellerEmail)).singleElement()
                .satisfies(email -> assertThat(email.subject()).isEqualTo("Toyota Axio 2016"));
    }

    @Test
    void sellersHearWhenAnAdNeedsAPaidSlotAndAboutTheirPayments() throws Exception {
        UUID adId = UUID.randomUUID();
        commerce.handle(envelope("SlotRejected", adId, Map.of("adId", adId, "userId", seller, "categoryId", 8,
                "slotPrice", 2500, "currency", "LKR")));
        UUID payment = UUID.randomUUID();
        commerce.handle(envelope("PaymentSucceeded", payment, Map.of("paymentId", payment, "userId", seller,
                "categoryId", 8, "quantity", 5, "amount", 11250, "currency", "LKR")));
        commerce.handle(envelope("SlotReserved", adId, Map.of("adId", adId, "userId", seller, "source", "CREDIT")));

        JsonNode feed = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        assertThat(feed.at("/items").findValuesAsString("type")).containsExactly("PAYMENT_SUCCEEDED", "SLOT_NEEDED", "WELCOME");
        assertThat(feed.at("/items/0/title").asString()).isEqualTo("Payment received: 5 ad slots");
        assertThat(feed.at("/items/1/body").asString()).contains("Rs 2,500");
        assertThat(feed.at("/items/1/link").asString()).isEqualTo("/seller/billing?category=8&ad=" + adId);

        // Receipts cannot be switched off.
        mvc.perform(put("/api/v1/notifications/preferences").with(user(seller)).contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"category\":\"PAYMENTS\",\"inApp\":false,\"email\":false}]"))
                .andExpect(jsonPath("$[?(@.category == 'PAYMENTS')].email").value(true));
        dispatcher.sendDue();
        assertThat(outbox.to(sellerEmail)).extracting(EmailSender.OutgoingEmail::subject)
                .containsExactlyInAnyOrder("Your ad is waiting for a slot", "Payment received: 5 ad slots");
    }

    @Test
    void biddersHearWhenOutbidOrTheyWinAndSellersHowItEnded() throws Exception {
        UUID winner = UUID.randomUUID();
        UUID auction = UUID.randomUUID();
        commerce.handle(envelope("BidPlaced", auction, Map.of("auctionId", auction, "title", "Toyota Aqua", "slug", "aqua",
                "bidderId", winner, "previousLeaderId", seller, "amount", 1050000, "currency", "LKR")));
        commerce.handle(envelope("AuctionEnded", auction, Map.of("auctionId", auction, "title", "Toyota Aqua", "slug", "aqua",
                "sellerId", seller, "winnerId", winner, "finalPrice", 1050000, "currency", "LKR", "outcome", "SOLD",
                "bidCount", 3)));

        JsonNode feed = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        assertThat(feed.at("/items").findValuesAsString("type")).containsExactly("AUCTION_ENDED", "OUTBID", "WELCOME");
        assertThat(feed.at("/items/0/title").asString()).isEqualTo("Your auction sold: Toyota Aqua");
        assertThat(feed.at("/items/0/body").asString()).contains("Rs 1,050,000 after 3 bids");
        assertThat(body(mvc.perform(get("/api/v1/notifications").with(user(winner)))).at("/items/0/type").asString())
                .isEqualTo("AUCTION_WON");
    }

    @Test
    void dealersHearAboutPreOrdersAndBuyersFollowTheirs() throws Exception {
        UUID buyer = UUID.randomUUID();
        UUID preorder = UUID.randomUUID();
        Map<String, Object> about = Map.of("preorderId", preorder, "adId", UUID.randomUUID(), "title", "BYD Atto 3",
                "slug", "atto-3", "sellerId", seller, "buyerId", buyer);
        commerce.handle(envelope("PreorderRegistered", preorder, with(about, Map.of("buyerName", "Nimal Perera",
                "registered", 10, "places", 10))));
        commerce.handle(envelope("PreorderStageChanged", preorder, with(about, Map.of("stage", "At the port",
                "note", "Unloading on Thursday", "completed", false))));
        commerce.handle(envelope("PreorderDepositRecorded", preorder, with(about, Map.of("amount", 500000,
                "currency", "LKR", "paidOn", "2026-10-05"))));
        commerce.handle(envelope("PreorderMessagePosted", preorder, Map.of("preorderId", preorder, "adId", UUID.randomUUID(),
                "title", "BYD Atto 3", "senderId", seller, "recipientId", buyer, "preview", "The ship is early")));
        commerce.handle(envelope("PreorderCancelled", preorder, with(about, Map.of("buyerName", "Nimal Perera",
                "reason", "Bought one in stock"))));

        JsonNode dealers = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        assertThat(dealers.at("/items").findValuesAsString("type"))
                .containsExactly("PREORDER_CLOSED", "PREORDER_REGISTERED", "WELCOME");
        assertThat(dealers.at("/items/0/title").asString()).isEqualTo("Nimal Perera cancelled their pre-order");
        assertThat(dealers.at("/items/1/title").asString()).isEqualTo("All 10 places taken: BYD Atto 3");
        assertThat(dealers.at("/items/1/link").asString()).isEqualTo("/preorders/" + preorder);

        JsonNode buyers = body(mvc.perform(get("/api/v1/notifications").with(user(buyer))));
        assertThat(buyers.at("/items").findValuesAsString("type"))
                .containsExactly("PREORDER_NOTE", "PREORDER_DEPOSIT", "PREORDER_STAGE");
        assertThat(buyers.at("/items/2/title").asString()).isEqualTo("BYD Atto 3: At the port");
        assertThat(buyers.at("/items/2/body").asString()).isEqualTo("Unloading on Thursday");
        assertThat(buyers.at("/items/1/body").asString()).contains("Rs 500,000, paid on 2026-10-05");
    }

    @Test
    void stationOwnersHearAboutApprovalBookingsAndReviewsAndCustomersHearTheAnswer() throws Exception {
        UUID customer = UUID.randomUUID();
        UUID station = UUID.randomUUID();
        UUID booking = UUID.randomUUID();
        // Wednesday 28 October 2026, 10:00 in Colombo.
        String tenAm = "2026-10-28T04:30:00Z";
        stations.handle(envelope("StationApproved", station, Map.of("stationId", station, "ownerId", seller,
                "name", "Hill Country Motors", "slug", "hill-country-motors-kandy-a1b2c3")));
        stations.handle(envelope("BookingRequested", station, Map.of("stationId", station, "bookingId", booking,
                "ownerId", seller, "stationName", "Hill Country Motors", "customerName", "Nimal Perera",
                "serviceName", "Full service", "startsAt", tenAm)));
        stations.handle(envelope("BookingAccepted", station, Map.of("stationId", station, "bookingId", booking,
                "customerId", customer, "stationName", "Hill Country Motors", "stationSlug", "hill-country-motors-kandy-a1b2c3",
                "serviceName", "Full service", "startsAt", tenAm, "message", "Bay 2, please")));
        stations.handle(envelope("ReviewPosted", station, Map.of("stationId", station, "reviewId", UUID.randomUUID(),
                "ownerId", seller, "stationName", "Hill Country Motors", "authorName", "Nimal Perera", "rating", 5,
                "comment", "Quick and honest")));

        JsonNode owner = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        assertThat(owner.at("/items").findValuesAsString("type"))
                .containsExactly("STATION_REVIEW", "BOOKING_REQUESTED", "STATION_LIVE", "WELCOME");
        assertThat(owner.at("/items/1/body").asString())
                .isEqualTo("Nimal Perera asked for Full service on Wed 28 Oct, 10:00 AM. Accept or decline it.");
        assertThat(owner.at("/items/1/link").asString()).isEqualTo("/account/stations/" + station + "/bookings");
        assertThat(owner.at("/items/2/link").asString()).isEqualTo("/stations/hill-country-motors-kandy-a1b2c3");

        JsonNode customers = body(mvc.perform(get("/api/v1/notifications").with(user(customer))));
        assertThat(customers.at("/items/0/title").asString()).isEqualTo("Booking confirmed at Hill Country Motors");
        assertThat(customers.at("/items/0/body").asString())
                .isEqualTo("Full service on Wed 28 Oct, 10:00 AM is booked. \u201cBay 2, please\u201d");

        // The approval and the request are emailed now; the review waits for the digest.
        assertThat(jdbc.sql("SELECT delivery FROM email_queue WHERE user_id = :id AND category = 'STATIONS' ")
                .param("id", seller).query(String.class).list()).containsExactlyInAnyOrder("IMMEDIATE", "IMMEDIATE", "DIGEST");
    }

    @Test
    void busOperatorsHearAboutTripsAndTravellersHearThePrice() throws Exception {
        UUID traveller = UUID.randomUUID();
        UUID bus = UUID.randomUUID();
        UUID request = UUID.randomUUID();
        UUID trip = UUID.randomUUID();
        Map<String, Object> about = Map.of("busId", bus, "requestId", request, "busName", "Hill Rider luxury coach",
                "tripTitle", "Office trip to the hills");
        rentals.handle(envelope("TripRequested", bus, with(about, Map.of("ownerId", seller, "travellerName", "Nimal Perera",
                "startsOn", "2026-11-07", "endsOn", "2026-11-09", "groupSize", 25, "distanceKm", 380))));
        rentals.handle(envelope("TripQuoted", bus, with(about, Map.of("travellerId", traveller, "tripId", trip,
                "amount", 95000, "message", "Fuel and the crew's rooms included"))));
        rentals.handle(envelope("TripConfirmed", bus, with(about, Map.of("ownerId", seller, "travellerName", "Nimal Perera",
                "startsOn", "2026-11-07", "endsOn", "2026-11-09", "amount", 95000))));

        JsonNode operator = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        assertThat(operator.at("/items").findValuesAsString("type")).startsWith("TRIP_CONFIRMED", "TRIP_REQUESTED");
        assertThat(operator.at("/items/1/body").asString()).isEqualTo("Nimal Perera asks for Sat 7 Nov to Mon 9 Nov: "
                + "\u201cOffice trip to the hills\u201d, 25 people, about 380 km. Send your price or decline.");
        assertThat(operator.at("/items/1/link").asString()).isEqualTo("/account/rentals/trip-requests/" + request);
        assertThat(operator.at("/items/0/title").asString()).isEqualTo("Trip confirmed: Hill Rider luxury coach, Sat 7 Nov to Mon 9 Nov");

        JsonNode travellers = body(mvc.perform(get("/api/v1/notifications").with(user(traveller))));
        assertThat(travellers.at("/items/0/title").asString()).isEqualTo("Hill Rider luxury coach quoted Rs 95,000");
        assertThat(travellers.at("/items/0/link").asString()).isEqualTo("/account/trips/" + trip);
        assertThat(travellers.at("/items/0/category").asString()).isEqualTo("TRIPS");
    }

    @Test
    void rentalOwnersHearAboutRequestsAndRentersHearTheAnswer() throws Exception {
        UUID renter = UUID.randomUUID();
        UUID vehicle = UUID.randomUUID();
        Map<String, Object> about = Map.of("vehicleId", vehicle, "bookingId", UUID.randomUUID(), "title", "Toyota Axio 2018 hybrid");
        rentals.handle(envelope("RentalRequested", vehicle, with(about, Map.of("ownerId", seller, "renterName", "Nimal Perera",
                "startsOn", "2026-11-07", "endsOn", "2026-11-09", "withDriver", true, "total", 23000))));
        rentals.handle(envelope("RentalAccepted", vehicle, with(about, Map.of("renterId", renter, "slug", "toyota-axio-kandy-a1b2c3",
                "startsOn", "2026-11-07", "endsOn", "2026-11-09", "message", "Bring your licence", "deposit", 25000))));
        rentals.handle(envelope("RentalCompleted", vehicle, with(about, Map.of("renterId", renter, "slug", "toyota-axio-kandy-a1b2c3"))));

        JsonNode owner = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        assertThat(owner.at("/items/0/type").asString()).isEqualTo("RENTAL_REQUESTED");
        assertThat(owner.at("/items/0/body").asString())
                .isEqualTo("Nimal Perera asked for Sat 7 Nov to Mon 9 Nov, with your driver, Rs 23,000. Accept or decline it.");
        assertThat(owner.at("/items/0/link").asString()).isEqualTo("/account/rentals/requests");

        JsonNode renters = body(mvc.perform(get("/api/v1/notifications").with(user(renter))));
        assertThat(renters.at("/items").findValuesAsString("type")).containsExactly("RENTAL_COMPLETED", "RENTAL_ANSWERED");
        assertThat(renters.at("/items/1/title").asString()).isEqualTo("Rental confirmed: Toyota Axio 2018 hybrid");
        assertThat(renters.at("/items/1/body").asString()).isEqualTo(
                "Sat 7 Nov to Mon 9 Nov are yours. The owner asks for a deposit of Rs 25,000. \u201cBring your licence\u201d");
    }

    @Test
    void aDealerWebsitesCustomerIsSentBackToThatSite() throws Exception {
        UUID customer = UUID.randomUUID();
        UUID store = UUID.randomUUID();
        UUID preorder = UUID.randomUUID();
        String address = "hiruni-" + customer + "@example.com";
        when(dealerSites.find("colombo-prestige")).thenReturn(Optional.of(new DealerSites.DealerSite("colombo-prestige",
                "Colombo Prestige Motors", null, "sales@colombo.example", "#0f766e", "The Colombo team")));
        when(dealerSites.urlOf("colombo-prestige")).thenReturn("http://colombo-prestige.localhost:3000");
        identity.handle(envelope("UserRegistered", customer, Map.of("userId", customer, "email", address,
                "displayName", "Hiruni Silva", "emailVerified", true, "siteId", store, "siteHandle", "colombo-prestige")));
        commerce.handle(envelope("PreorderStageChanged", preorder, Map.of("preorderId", preorder, "adId", UUID.randomUUID(),
                "title", "BYD Atto 3", "slug", "atto-3", "sellerId", seller, "buyerId", customer, "stage", "At the port",
                "completed", false)));

        RequestPostProcessor asCustomer = jwt().jwt(token -> token.subject(customer.toString())
                        .claim("roles", List.of("CUSTOMER")).claim("site", store.toString()).claim("email_verified", true))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
        JsonNode feed = body(mvc.perform(get("/api/v1/notifications").with(asCustomer)).andExpect(status().isOk()));
        assertThat(feed.at("/items").findValuesAsString("type")).containsExactly("PREORDER_STAGE", "WELCOME");
        assertThat(feed.at("/items/0/link").asString()).isEqualTo("/account/preorders/" + preorder);
        assertThat(feed.at("/items/1/title").asString()).isEqualTo("Welcome, Hiruni");

        dispatcher.sendDue();
        EmailSender.OutgoingEmail email = outbox.to(address).getFirst();
        assertThat(email.actionUrl()).isEqualTo("http://colombo-prestige.localhost:3000/account/preorders/" + preorder);
        assertThat(email.settingsUrl()).isEqualTo("http://colombo-prestige.localhost:3000/account/settings");
        assertThat(email.brand().name()).isEqualTo("Colombo Prestige Motors");
        assertThat(email.brand().replyTo()).isEqualTo("sales@colombo.example");
    }

    @Test
    void buyersHearAboutVehiclesForTheirWantedRequests() throws Exception {
        UUID buyer = UUID.randomUUID();
        UUID request = UUID.randomUUID();
        Map<String, Object> about = Map.of("requestId", request, "buyerId", buyer, "requestTitle", "Hybrid hatchback",
                "adId", UUID.randomUUID(), "adSlug", "aqua", "adTitle", "Toyota Aqua", "price", 6750000, "currency", "LKR",
                "city", "Kandy");
        searches.handle(envelope("WantedMatched", request, with(about, Map.of("offered", false))));
        searches.handle(envelope("WantedMatched", request, with(about, Map.of("offered", true, "adSlug", "vezel",
                "adTitle", "Honda Vezel", "message", "Worth a look"))));

        JsonNode feed = body(mvc.perform(get("/api/v1/notifications").with(user(buyer))));
        assertThat(feed.at("/items").findValuesAsString("type")).containsExactly("WANTED_OFFER", "WANTED_MATCH");
        assertThat(feed.at("/items/0/title").asString()).startsWith("A seller offered you Honda Vezel");
        assertThat(feed.at("/items/0/body").asString()).isEqualTo("For “Hybrid hatchback”: “Worth a look”");
        assertThat(feed.at("/items/1/body").asString()).isEqualTo("It fits “Hybrid hatchback” in Kandy.");
        assertThat(feed.at("/items/1/link").asString()).isEqualTo("/wanted/" + request);
    }

    private static Map<String, Object> with(Map<String, Object> base, Map<String, Object> extra) {
        Map<String, Object> merged = new HashMap<>(base);
        merged.putAll(extra);
        return merged;
    }

    @Test
    void unconfirmedOrSuspendedAccountsGetNoEmail() {
        UUID buyer = UUID.randomUUID();
        String address = "nimal-" + buyer + "@example.com";
        identity.handle(envelope("UserRegistered", buyer, Map.of("userId", buyer, "email", address,
                "displayName", "Nimal", "emailVerified", false)));
        UUID conversation = UUID.randomUUID();
        chats.handle(envelope("MessageSent", conversation, Map.of("conversationId", conversation, "recipientId", buyer,
                "senderName", "Kamal", "adTitle", "Toyota Aqua", "preview", "Yes", "recipientConnected", false)));

        dispatcher.sendDue();
        assertThat(outbox.to(address)).isEmpty();
        assertThat(jdbc.sql("SELECT status FROM email_queue WHERE user_id = :id").param("id", buyer)
                .query(String.class).single()).isEqualTo("SKIPPED");
    }

    @Test
    void oldEventsUpdateStateButNotifyNobody() throws Exception {
        UUID buyer = UUID.randomUUID();
        identity.handle(envelope(UUID.randomUUID(), "UserRegistered", buyer, Map.of("userId", buyer,
                "email", "late@example.com", "displayName", "Late", "emailVerified", true), Instant.now().minus(Duration.ofDays(3))));

        mvc.perform(get("/api/v1/notifications/unread-count").with(user(buyer))).andExpect(jsonPath("$.count").value(0));
        assertThat(jdbc.sql("SELECT email FROM recipients WHERE user_id = :id").param("id", buyer)
                .query(String.class).single()).isEqualTo("late@example.com");
    }

    @Test
    void peopleReadOnlyTheirOwnNotifications() throws Exception {
        JsonNode feed = body(mvc.perform(get("/api/v1/notifications").with(user(seller))));
        String welcome = feed.at("/items/0/id").asString();

        mvc.perform(post("/api/v1/notifications/" + welcome + "/read").with(user(UUID.randomUUID())))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/notifications/" + welcome + "/read").with(user(seller)))
                .andExpect(jsonPath("$.read").value(true));
        mvc.perform(post("/api/v1/notifications/read-all").with(user(seller))).andExpect(jsonPath("$.count").value(0));
        mvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
    }
}
