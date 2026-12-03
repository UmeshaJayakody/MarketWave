package com.marketwave.chat;

import com.marketwave.chat.application.port.AdCatalog.ChatableAd;
import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Buyers and sellers talking about ads, over the REST API, against real Postgres and Redis. */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class, FakeAdCatalog.Config.class, FakeRentalCatalog.Config.class})
class ChatFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private FakeAdCatalog ads;
    @Autowired
    private FakeRentalCatalog rentals;
    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();

    private final UUID buyer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();

    @AfterEach
    void listingIsBack() {
        ads.setDown(false);
    }

    private static RequestPostProcessor user(UUID id, String name, boolean verified) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", name)
                        .claim("roles", List.of("BUYER")).claim("email_verified", verified))
                .authorities(new SimpleGrantedAuthority("ROLE_BUYER"));
    }

    private RequestPostProcessor nimal() {
        return user(buyer, "Nimal", true);
    }

    private RequestPostProcessor kamal() {
        return user(seller, "Kamal", true);
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private ResultActions ask(RequestPostProcessor who, UUID adId, String text, UUID clientMessageId) throws Exception {
        return mvc.perform(post("/api/v1/chat/conversations").with(who).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new Start(adId, text, clientMessageId))));
    }

    private ResultActions say(RequestPostProcessor who, String conversationId, String text) throws Exception {
        return mvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/messages").with(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new Send(text, UUID.randomUUID()))));
    }

    record Start(UUID adId, String body, UUID clientMessageId) {
    }

    record Send(String body, UUID clientMessageId) {
    }

    @Test
    void aRenterAsksTheOwnerAboutAVehicleForRent() throws Exception {
        UUID vehicleId = rentals.add(seller, true).id();
        String start = "{\"rentalId\":\"%s\",\"body\":\"Is it free next weekend?\",\"clientMessageId\":\"%s\"}";

        JsonNode started = body(mvc.perform(post("/api/v1/chat/conversations").with(nimal()).contentType(MediaType.APPLICATION_JSON)
                .content(start.formatted(vehicleId, UUID.randomUUID()))).andExpect(status().isCreated()));
        assertThat(started.at("/conversation/ad/subject").asString()).isEqualTo("RENTAL");
        assertThat(started.at("/conversation/ad/title").asString()).isEqualTo("Toyota Axio 2018 hybrid");
        assertThat(started.at("/conversation/other/name").asString()).isEqualTo("Hill Country Rentals");

        // Writing again continues the same conversation; an ad and a rental with one ID never share one.
        mvc.perform(post("/api/v1/chat/conversations").with(nimal()).contentType(MediaType.APPLICATION_JSON)
                        .content(start.formatted(vehicleId, UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversation.id").value(started.at("/conversation/id").asString()));
        mvc.perform(get("/api/v1/chat/conversations").with(kamal()))
                .andExpect(jsonPath("$.items[0].ad.subject").value("RENTAL"))
                .andExpect(jsonPath("$.items[0].role").value("SELLER"));

        // One subject per message, and not a vehicle that isn't for rent.
        mvc.perform(post("/api/v1/chat/conversations").with(nimal()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Hello\",\"clientMessageId\":\"%s\"}".formatted(UUID.randomUUID())))
                .andExpect(jsonPath("$.code").value("SUBJECT_REQUIRED"));
        mvc.perform(post("/api/v1/chat/conversations").with(nimal()).contentType(MediaType.APPLICATION_JSON)
                        .content(start.formatted(rentals.add(seller, false).id(), UUID.randomUUID())))
                .andExpect(jsonPath("$.code").value("RENTAL_NOT_AVAILABLE"));
    }

    @Test
    void aTravellerAsksABusOperatorAboutTheirTrip() throws Exception {
        UUID busId = rentals.addBus(seller, true).id();
        String start = "{\"tripBusId\":\"%s\",\"body\":\"Can the bus wait at Kandy overnight?\",\"clientMessageId\":\"%s\"}";

        JsonNode started = body(mvc.perform(post("/api/v1/chat/conversations").with(nimal()).contentType(MediaType.APPLICATION_JSON)
                .content(start.formatted(busId, UUID.randomUUID()))).andExpect(status().isCreated()));
        assertThat(started.at("/conversation/ad/subject").asString()).isEqualTo("TRIP");
        assertThat(started.at("/conversation/ad/title").asString()).isEqualTo("Hill Rider luxury coach");
        assertThat(started.at("/conversation/other/name").asString()).isEqualTo("Hill Country Tours");

        // Writing again continues it; the operator sees it in their inbox and answers.
        mvc.perform(post("/api/v1/chat/conversations").with(nimal()).contentType(MediaType.APPLICATION_JSON)
                        .content(start.formatted(busId, UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversation.id").value(started.at("/conversation/id").asString()));
        mvc.perform(get("/api/v1/chat/conversations").with(kamal()))
                .andExpect(jsonPath("$.items[0].ad.subject").value("TRIP"))
                .andExpect(jsonPath("$.items[0].role").value("SELLER"));
        say(kamal(), started.at("/conversation/id").asString(), "Yes, the crew stays with the bus.")
                .andExpect(status().isCreated());

        // Not a bus that isn't taking trips, and only one subject per message.
        mvc.perform(post("/api/v1/chat/conversations").with(nimal()).contentType(MediaType.APPLICATION_JSON)
                        .content(start.formatted(rentals.addBus(seller, false).id(), UUID.randomUUID())))
                .andExpect(jsonPath("$.code").value("BUS_NOT_AVAILABLE"));
        mvc.perform(post("/api/v1/chat/conversations").with(nimal()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentalId\":\"%s\",\"tripBusId\":\"%s\",\"body\":\"Hi\",\"clientMessageId\":\"%s\"}"
                                .formatted(UUID.randomUUID(), busId, UUID.randomUUID())))
                .andExpect(jsonPath("$.code").value("SUBJECT_REQUIRED"));
    }

    @Test
    void aBuyerAsksTheSellerRepliesAndBothSeeWhatIsRead() throws Exception {
        ChatableAd ad = ads.add(seller);
        UUID firstMessage = UUID.randomUUID();

        // The buyer asks; the conversation opens with the ad's details as they were.
        JsonNode started = body(ask(nimal(), ad.id(), "Hi, is it still available?", firstMessage)
                .andExpect(status().isCreated()));
        String conversationId = started.at("/conversation/id").asString();
        assertThat(started.at("/conversation/role").asString()).isEqualTo("BUYER");
        assertThat(started.at("/conversation/other/name").asString()).isEqualTo("Kamal");
        assertThat(started.at("/conversation/ad/title").asString()).isEqualTo("Toyota Aqua 2017 G grade");
        assertThat(started.at("/message/seq").asLong()).isEqualTo(1);

        // A retry of the same send (say, after a timeout) is answered with the original message.
        JsonNode retried = body(ask(nimal(), ad.id(), "Hi, is it still available?", firstMessage).andExpect(status().isOk()));
        assertThat(retried.at("/message/id").asString()).isEqualTo(started.at("/message/id").asString());

        // The seller sees one unread conversation, from Nimal.
        mvc.perform(get("/api/v1/chat/unread").with(kamal())).andExpect(jsonPath("$.conversations").value(1));
        mvc.perform(get("/api/v1/chat/conversations").with(kamal()))
                .andExpect(jsonPath("$.items[0].id").value(conversationId))
                .andExpect(jsonPath("$.items[0].other.name").value("Nimal"))
                .andExpect(jsonPath("$.items[0].unread").value(1))
                .andExpect(jsonPath("$.items[0].lastMessageMine").value(false));

        // Replying counts as reading; the buyer now has one unread.
        say(kamal(), conversationId, "Yes! Come for a test drive on Saturday.").andExpect(status().isCreated())
                .andExpect(jsonPath("$.seq").value(2));
        mvc.perform(get("/api/v1/chat/unread").with(kamal())).andExpect(jsonPath("$.conversations").value(0));
        mvc.perform(get("/api/v1/chat/conversations/" + conversationId).with(nimal()))
                .andExpect(jsonPath("$.unread").value(1))
                .andExpect(jsonPath("$.otherReadSeq").value(2));

        // The buyer reads; the seller sees their message as seen.
        mvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/read").with(nimal()))
                .andExpect(jsonPath("$.readSeq").value(2))
                .andExpect(jsonPath("$.unread").value(0));
        mvc.perform(get("/api/v1/chat/conversations/" + conversationId).with(kamal()))
                .andExpect(jsonPath("$.otherReadSeq").value(2));

        // The ad page can offer to continue this conversation.
        mvc.perform(get("/api/v1/chat/conversations/by-ad/" + ad.id()).with(nimal()))
                .andExpect(jsonPath("$.id").value(conversationId));
        mvc.perform(get("/api/v1/chat/conversations/by-ad/" + UUID.randomUUID()).with(nimal()))
                .andExpect(status().isNoContent());

        // Each new message (not the retry) went to the outbox for notification-service.
        List<String> recipients = jdbc.sql("""
                        SELECT payload ->> 'recipientId' FROM outbox_events
                        WHERE aggregate_id = :id AND event_type = 'MessageSent' ORDER BY id""")
                .param("id", conversationId).query(String.class).list();
        assertThat(recipients).containsExactly(seller.toString(), buyer.toString());
    }

    @Test
    void messagesPageFromNewestToOldest() throws Exception {
        String conversationId = body(ask(nimal(), ads.add(seller).id(), "1", UUID.randomUUID()))
                .at("/conversation/id").asString();
        for (int i = 2; i <= 5; i++) {
            say(i % 2 == 0 ? kamal() : nimal(), conversationId, String.valueOf(i)).andExpect(status().isCreated());
        }

        String base = "/api/v1/chat/conversations/" + conversationId + "/messages?limit=2";
        JsonNode first = body(mvc.perform(get(base).with(kamal())));
        assertThat(first.at("/items").findValuesAsString("body")).containsExactly("5", "4");
        JsonNode second = body(mvc.perform(get(base + "&before=" + first.at("/nextCursor").asString()).with(kamal())));
        assertThat(second.at("/items").findValuesAsString("body")).containsExactly("3", "2");
        JsonNode last = body(mvc.perform(get(base + "&before=" + second.at("/nextCursor").asString()).with(kamal())));
        assertThat(last.at("/items").findValuesAsString("body")).containsExactly("1");
        assertThat(last.at("/nextCursor").isNull()).isTrue();
    }

    @Test
    void theInboxShowsTheMostRecentConversationFirst() throws Exception {
        String older = body(ask(nimal(), ads.add(seller).id(), "About the Aqua", UUID.randomUUID())).at("/conversation/id").asString();
        String newer = body(ask(nimal(), ads.add(UUID.randomUUID()).id(), "About the Vezel", UUID.randomUUID()))
                .at("/conversation/id").asString();

        JsonNode page = body(mvc.perform(get("/api/v1/chat/conversations?limit=1").with(nimal())));
        assertThat(page.at("/items/0/id").asString()).isEqualTo(newer);
        JsonNode next = body(mvc.perform(get("/api/v1/chat/conversations?limit=1&cursor=" + page.at("/nextCursor").asString())
                .with(nimal())));
        assertThat(next.at("/items/0/id").asString()).isEqualTo(older);

        // A new message moves the older conversation back to the top.
        say(kamal(), older, "Still interested?").andExpect(status().isCreated());
        mvc.perform(get("/api/v1/chat/conversations").with(nimal())).andExpect(jsonPath("$.items[0].id").value(older));
    }

    @Test
    void buyersOfADealersAdTalkToTheStore() throws Exception {
        ChatableAd ad = ads.add(seller, "Lanka Auto Traders", UUID.randomUUID(), "ACTIVE");

        ask(nimal(), ad.id(), "Do you take trade-ins?", UUID.randomUUID()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.conversation.other.name").value("Lanka Auto Traders"))
                .andExpect(jsonPath("$.conversation.other.store").value(true));
    }

    @Test
    void aDealerWebsitesCustomerWritesToThatDealerOnly() throws Exception {
        UUID store = UUID.randomUUID();
        ChatableAd ours = ads.add(seller, "Colombo Prestige Motors", store, "ACTIVE");
        ChatableAd anotherDealers = ads.add(seller, "Kandy Hill Autos", UUID.randomUUID(), "ACTIVE");
        UUID hiruni = UUID.randomUUID();
        RequestPostProcessor customer = jwt().jwt(token -> token.subject(hiruni.toString())
                        .claim("email", "hiruni@example.com").claim("name", "Hiruni").claim("roles", List.of("CUSTOMER"))
                        .claim("site", store.toString()).claim("email_verified", true))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));

        ask(customer, anotherDealers.id(), "Is it available?", UUID.randomUUID()).andExpect(status().isNotFound());
        ask(customer, ours.id(), "Is it available?", UUID.randomUUID()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.conversation.other.store").value(true));

        // The dealer sees the customer wrote from their website.
        mvc.perform(get("/api/v1/chat/conversations").with(kamal()))
                .andExpect(jsonPath("$.items[0].other.name").value("Hiruni"))
                .andExpect(jsonPath("$.items[0].other.website").value(true));
    }

    @Test
    void nobodyElseCanReadOrWriteAConversation() throws Exception {
        String conversationId = body(ask(nimal(), ads.add(seller).id(), "Hello", UUID.randomUUID())).at("/conversation/id").asString();
        RequestPostProcessor stranger = user(UUID.randomUUID(), "Sunil", true);

        mvc.perform(get("/api/v1/chat/conversations/" + conversationId).with(stranger)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/chat/conversations/" + conversationId + "/messages").with(stranger)).andExpect(status().isNotFound());
        say(stranger, conversationId, "Hi").andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/chat/conversations")).andExpect(status().isUnauthorized());
    }

    @Nested
    class StartingAConversation {

        @Test
        void needsALiveAdThatIsNotYourOwn() throws Exception {
            ask(kamal(), ads.add(seller).id(), "Hi", UUID.randomUUID()).andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("OWN_AD"));
            ask(nimal(), ads.add(seller, "Kamal", null, "SOLD").id(), "Hi", UUID.randomUUID())
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("AD_NOT_AVAILABLE"));
            ask(nimal(), UUID.randomUUID(), "Hi", UUID.randomUUID()).andExpect(status().isNotFound());
            ask(nimal(), ads.add(seller).id(), "   ", UUID.randomUUID()).andExpect(status().isBadRequest());
        }

        @Test
        void needsAConfirmedEmail() throws Exception {
            ask(user(buyer, "Nimal", false), ads.add(seller).id(), "Hi", UUID.randomUUID())
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
        }

        @Test
        void isLimitedPerDayAgainstSpam() throws Exception {
            for (int i = 0; i < 3; i++) {
                ask(nimal(), ads.add(UUID.randomUUID()).id(), "Hi", UUID.randomUUID()).andExpect(status().isCreated());
            }
            ask(nimal(), ads.add(UUID.randomUUID()).id(), "Hi", UUID.randomUUID())
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.code").value("TOO_MANY_CONVERSATIONS"));
        }

        @Test
        void failsFastWhenListingIsDownButExistingConversationsKeepWorking() throws Exception {
            ChatableAd ad = ads.add(seller);
            String conversationId = body(ask(nimal(), ad.id(), "Hello", UUID.randomUUID())).at("/conversation/id").asString();
            ads.setDown(true);

            ask(nimal(), ads.add(UUID.randomUUID()).id(), "Hi", UUID.randomUUID())
                    .andExpect(status().isServiceUnavailable());
            ask(nimal(), ad.id(), "Still here?", UUID.randomUUID()).andExpect(status().isOk());
            say(kamal(), conversationId, "Yes").andExpect(status().isCreated());
        }
    }
}
