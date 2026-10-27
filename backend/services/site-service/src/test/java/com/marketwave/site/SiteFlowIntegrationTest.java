package com.marketwave.site;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import com.marketwave.site.domain.StoreMember;
import com.marketwave.site.domain.StoreMemberRepository;
import com.marketwave.site.domain.StoreRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A dealer opens a store, builds and publishes its website, and rolls it back, against real Postgres and Redis. */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class SiteFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private StoreMemberRepository members;

    private final JsonMapper json = JsonMapper.builder().build();

    private static RequestPostProcessor user(UUID id, boolean verified, String... roles) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", "Dealer")
                        .claim("roles", List.of(roles)).claim("email_verified", verified))
                .authorities(Arrays.stream(roles).<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    private static RequestPostProcessor seller(UUID id) {
        return user(id, true, "BUYER", "SELLER");
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private String uniqueHandle() {
        return "dealer-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private JsonNode openStore(UUID owner, String handle) throws Exception {
        return body(mvc.perform(post("/api/v1/stores").with(seller(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Lanka Auto Traders","handle":"%s","city":"Kandy","phone":"081 222 3333","templateId":"showroom"}
                                """.formatted(handle)))
                .andExpect(status().isCreated()));
    }

    @Test
    void openBuildPublishAndRollBackAWebsite() throws Exception {
        UUID owner = UUID.randomUUID();
        String handle = uniqueHandle();

        // Open the store: its site is drafted from the template, filled with the store's details.
        JsonNode store = openStore(owner, handle);
        String storeId = store.at("/store/id").asString();
        assertThat(store.at("/role").asString()).isEqualTo("OWNER");
        mvc.perform(get("/api/v1/stores/handles/" + handle)).andExpect(jsonPath("$.available").value(false));
        mvc.perform(get("/api/v1/stores/handles/admin")).andExpect(jsonPath("$.reason").value("That address is reserved"));

        // Before publishing, visitors get a "coming soon" (no document), not a 404.
        mvc.perform(get("/api/v1/sites/" + handle)).andExpect(status().isOk())
                .andExpect(jsonPath("$.store.name").value("Lanka Auto Traders"))
                .andExpect(jsonPath("$.document").doesNotExist());

        // The editor loads the draft and autosaves a change with If-Match.
        ResultActions loaded = mvc.perform(get("/api/v1/stores/" + storeId + "/site").with(seller(owner))).andExpect(status().isOk());
        String etag = loaded.andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        ObjectNode draft = (ObjectNode) body(loaded).get("document");
        assertThat(draft.at("/pages/0/blocks/0/props/heading").asString()).isEqualTo("Quality vehicles in Kandy");
        ((ObjectNode) draft.at("/pages/0/blocks/0/props")).put("heading", "Kandy's favourite dealer");

        ResultActions saved = mvc.perform(put("/api/v1/stores/" + storeId + "/site").with(seller(owner))
                        .header(HttpHeaders.IF_MATCH, etag).contentType(MediaType.APPLICATION_JSON).content(draft.toString()))
                .andExpect(status().isOk());
        String newEtag = saved.andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(newEtag).isNotEqualTo(etag);

        // A second tab still holding the old version is stopped instead of overwriting.
        mvc.perform(put("/api/v1/stores/" + storeId + "/site").with(seller(owner)).header(HttpHeaders.IF_MATCH, etag)
                        .contentType(MediaType.APPLICATION_JSON).content(draft.toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));

        // Publish v1: visitors now get it (and the cached "coming soon" was evicted). Publishing
        // changes the site row too, so the editor continues with the ETag from this response.
        String afterPublish = mvc.perform(post("/api/v1/stores/" + storeId + "/site/publish").with(seller(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"First version\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.publishedVersion").value(1))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mvc.perform(get("/api/v1/sites/" + handle.toUpperCase()))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.document.pages[0].blocks[0].props.heading").value("Kandy's favourite dealer"));

        // v2 changes the theme; then restoring v1 publishes it again as v3.
        ((ObjectNode) draft.get("theme")).put("primary", "#dc2626");
        mvc.perform(put("/api/v1/stores/" + storeId + "/site").with(seller(owner)).header(HttpHeaders.IF_MATCH, newEtag)
                .contentType(MediaType.APPLICATION_JSON).content(draft.toString())).andExpect(status().isConflict());
        mvc.perform(put("/api/v1/stores/" + storeId + "/site").with(seller(owner)).header(HttpHeaders.IF_MATCH, afterPublish)
                .contentType(MediaType.APPLICATION_JSON).content(draft.toString())).andExpect(status().isOk());
        mvc.perform(post("/api/v1/stores/" + storeId + "/site/publish").with(seller(owner))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/sites/" + handle)).andExpect(jsonPath("$.document.theme.primary").value("#dc2626"));

        JsonNode versions = body(mvc.perform(get("/api/v1/stores/" + storeId + "/site/versions").with(seller(owner))));
        assertThat(versions).hasSize(2);
        assertThat(versions.get(0).get("live").asBoolean()).isTrue();
        String v1 = versions.get(1).get("id").asString();

        mvc.perform(post("/api/v1/stores/" + storeId + "/site/versions/" + v1 + "/restore").with(seller(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.publishedVersion").value(3));
        mvc.perform(get("/api/v1/sites/" + handle))
                .andExpect(jsonPath("$.version").value(3))
                .andExpect(jsonPath("$.document.theme.primary").value("#1d4ed8"));

        // Published stores appear in the dealer directory.
        mvc.perform(get("/api/v1/stores").param("q", "lanka auto"))
                .andExpect(jsonPath("$[?(@.handle == '" + handle + "')]").exists());

        // Other services learn about the store and the publications through the outbox.
        assertThat(jdbc.sql("SELECT event_type FROM outbox_events WHERE aggregate_id = :id ORDER BY id")
                .param("id", storeId).query(String.class).list())
                .containsExactly("StoreCreated", "SitePublished", "SitePublished", "SitePublished");
    }

    @Test
    void invalidDocumentsAreRejectedWithEveryProblem() throws Exception {
        UUID owner = UUID.randomUUID();
        String storeId = openStore(owner, uniqueHandle()).at("/store/id").asString();
        ResultActions loaded = mvc.perform(get("/api/v1/stores/" + storeId + "/site").with(seller(owner)));
        ObjectNode draft = (ObjectNode) body(loaded).get("document");
        ((ObjectNode) draft.at("/pages/0/blocks/0/props")).put("primaryLink", "javascript:alert(1)").remove("heading");

        mvc.perform(put("/api/v1/stores/" + storeId + "/site").with(seller(owner))
                        .header(HttpHeaders.IF_MATCH, loaded.andReturn().getResponse().getHeader(HttpHeaders.ETAG))
                        .contentType(MediaType.APPLICATION_JSON).content(draft.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SITE_DOCUMENT"))
                .andExpect(jsonPath("$.violations.length()").value(2));
    }

    @Test
    void staffRolesLimitWhatTeammatesCanDo() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID editor = UUID.randomUUID();
        String storeId = openStore(owner, uniqueHandle()).at("/store/id").asString();
        members.save(new StoreMember(UUID.fromString(storeId), editor, StoreRole.EDITOR, Instant.now()));

        mvc.perform(get("/api/v1/stores/" + storeId + "/site").with(seller(editor))).andExpect(status().isOk());
        mvc.perform(post("/api/v1/stores/" + storeId + "/site/publish").with(seller(editor)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("STORE_PERMISSION_REQUIRED"));
        // Strangers do not even learn the store's private side exists.
        mvc.perform(get("/api/v1/stores/" + storeId + "/site").with(seller(UUID.randomUUID()))).andExpect(status().isNotFound());
    }

    @Test
    void openingAStoreNeedsAVerifiedSellerAndAFreeHandle() throws Exception {
        UUID owner = UUID.randomUUID();
        String handle = uniqueHandle();
        String request = "{\"name\":\"Second\",\"handle\":\"%s\",\"phone\":\"0771234567\"}";

        mvc.perform(post("/api/v1/stores").with(user(owner, false, "BUYER", "SELLER")).contentType(MediaType.APPLICATION_JSON)
                .content(request.formatted(handle))).andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
        mvc.perform(post("/api/v1/stores").with(user(owner, true, "BUYER")).contentType(MediaType.APPLICATION_JSON)
                .content(request.formatted(handle))).andExpect(jsonPath("$.code").value("SELLER_ROLE_REQUIRED"));

        openStore(owner, handle);
        mvc.perform(post("/api/v1/stores").with(seller(UUID.randomUUID())).contentType(MediaType.APPLICATION_JSON)
                        .content(request.formatted(handle.toUpperCase())))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HANDLE_UNAVAILABLE"));
        mvc.perform(post("/api/v1/stores").with(seller(owner)).contentType(MediaType.APPLICATION_JSON)
                .content(request.formatted(uniqueHandle()))).andExpect(jsonPath("$.code").value("STORE_LIMIT"));
    }

    @Test
    void profileAndBlogShowOnThePublicSite() throws Exception {
        UUID owner = UUID.randomUUID();
        String handle = uniqueHandle();
        String storeId = openStore(owner, handle).at("/store/id").asString();

        mvc.perform(put("/api/v1/stores/" + storeId).with(seller(owner)).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Lanka Auto Traders","tagline":"Reconditioned imports since 2009","phone":"081 222 3333",
                         "whatsapp":"0771234567","city":"Kandy","country":"LK",
                         "openingHours":[{"day":"SAT","open":"09:00","close":"14:00"},{"day":"MON","open":"08:30","close":"17:30"}],
                         "social":{"facebook":"https://facebook.com/lankaauto"}}"""))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/sites/" + handle))
                .andExpect(jsonPath("$.store.tagline").value("Reconditioned imports since 2009"))
                .andExpect(jsonPath("$.store.openingHours[0].day").value("MON"))
                .andExpect(jsonPath("$.store.social.facebook").value("https://facebook.com/lankaauto"));
        mvc.perform(put("/api/v1/stores/" + storeId).with(seller(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X Motors\",\"openingHours\":[{\"day\":\"MON\",\"open\":\"18:00\",\"close\":\"09:00\"}]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_HOURS"));

        String post = body(mvc.perform(post("/api/v1/stores/" + storeId + "/posts").with(seller(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hybrid batteries explained\",\"body\":\"## What to check\\n\\nAsk for the health report.\"}"))
                .andExpect(status().isCreated())).get("id").asString();
        mvc.perform(get("/api/v1/sites/" + handle + "/posts")).andExpect(jsonPath("$.length()").value(0));
        String slug = body(mvc.perform(post("/api/v1/stores/" + storeId + "/posts/" + post + "/publish").with(seller(owner))))
                .get("slug").asString();
        mvc.perform(get("/api/v1/sites/" + handle + "/posts")).andExpect(jsonPath("$[0].title").value("Hybrid batteries explained"));
        mvc.perform(get("/api/v1/sites/" + handle + "/posts/" + slug)).andExpect(jsonPath("$.body").value(
                "## What to check\n\nAsk for the health report."));

        mvc.perform(post("/api/v1/stores/" + storeId + "/media").with(seller(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"image/png\",\"sizeBytes\":12000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicUrl").value(org.hamcrest.Matchers.startsWith("http")))
                .andExpect(header().doesNotExist("Location"));
    }
}
