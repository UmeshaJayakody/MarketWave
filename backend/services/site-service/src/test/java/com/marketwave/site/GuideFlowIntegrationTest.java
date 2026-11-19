package com.marketwave.site;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Staff write Reviews & guides; readers see only what is published. */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class GuideFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void clean() {
        jdbc.sql("TRUNCATE guides").update();
    }

    private static RequestPostProcessor user(String... roles) {
        UUID id = UUID.randomUUID();
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", "Editor")
                        .claim("roles", List.of(roles)).claim("email_verified", true))
                .authorities(Arrays.stream(roles).<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    private JsonNode create(RequestPostProcessor who, String title, String category) throws Exception {
        String body = mvc.perform(post("/api/v1/blog/admin/guides").with(who).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","excerpt":"What to look for.","body":"## Before you buy\\n\\nCheck the papers.",
                                 "category":"%s","brandSlug":"Toyota","modelSlug":"aqua"}""".formatted(title, category)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test
    void draftsArePrivateUntilPublished() throws Exception {
        RequestPostProcessor moderator = user("BUYER", "MODERATOR");
        JsonNode guide = create(moderator, "Buying a used Toyota Aqua", "buying-guide");
        String id = guide.get("id").stringValue();

        // The slug comes from the title, the make is normalised, and reading time is at least a minute.
        org.assertj.core.api.Assertions.assertThat(guide.get("slug").stringValue()).isEqualTo("buying-a-used-toyota-aqua");
        org.assertj.core.api.Assertions.assertThat(guide.get("brandSlug").stringValue()).isEqualTo("toyota");
        org.assertj.core.api.Assertions.assertThat(guide.get("readingMinutes").intValue()).isEqualTo(1);

        mvc.perform(get("/api/v1/blog/guides")).andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        mvc.perform(get("/api/v1/blog/guides/buying-a-used-toyota-aqua")).andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/blog/admin/guides/" + id + "/publish").with(moderator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        mvc.perform(get("/api/v1/blog/guides"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=300, public"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].category").value("BUYING_GUIDE"))
                .andExpect(jsonPath("$.items[0].body").doesNotExist())
                .andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(get("/api/v1/blog/guides/buying-a-used-toyota-aqua"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("## Before you buy\n\nCheck the papers."));

        // Filtered by category; an unknown category is a bad request.
        mvc.perform(get("/api/v1/blog/guides").param("category", "REVIEW")).andExpect(jsonPath("$.items", hasSize(0)));
        mvc.perform(get("/api/v1/blog/guides").param("category", "buying-guide")).andExpect(jsonPath("$.items", hasSize(1)));
        mvc.perform(get("/api/v1/blog/guides").param("category", "gossip")).andExpect(status().isBadRequest());

        mvc.perform(post("/api/v1/blog/admin/guides/" + id + "/unpublish").with(moderator)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/blog/guides")).andExpect(jsonPath("$.items", hasSize(0)));

        // The assistant's copy follows through the outbox: the text when it went live, then its withdrawal.
        org.assertj.core.api.Assertions.assertThat(jdbc.sql("SELECT event_type FROM outbox_events WHERE aggregate_id = :id ORDER BY id")
                .param("id", id).query(String.class).list()).containsExactly("GuidePublished", "GuideWithdrawn");
        org.assertj.core.api.Assertions.assertThat(jdbc.sql(
                        "SELECT payload::text FROM outbox_events WHERE aggregate_id = :id AND event_type = 'GuidePublished'")
                .param("id", id).query(String.class).single()).contains("Check the papers.").contains("BUYING_GUIDE");
    }

    @Test
    void onlyStaffWriteGuides() throws Exception {
        mvc.perform(post("/api/v1/blog/admin/guides").with(user("BUYER", "SELLER")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Not allowed\",\"body\":\"Text\",\"category\":\"NEWS\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/blog/admin/guides")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/blog/admin/guides").with(user("BUYER", "ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void titlesCanRepeatAndStaleEditsAreRefused() throws Exception {
        RequestPostProcessor admin = user("BUYER", "ADMIN");
        create(admin, "Monsoon driving tips", "SAFETY");
        JsonNode second = create(admin, "Monsoon driving tips", "SAFETY");
        org.assertj.core.api.Assertions.assertThat(second.get("slug").stringValue()).isEqualTo("monsoon-driving-tips-2");

        String id = second.get("id").stringValue();
        long version = second.get("version").longValue();
        String edit = """
                {"title":"Driving in the monsoon","body":"Slow down.","category":"SAFETY","version":%d}""";
        mvc.perform(put("/api/v1/blog/admin/guides/" + id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(edit.formatted(version)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Driving in the monsoon"))
                // The address stays the same when the title changes.
                .andExpect(jsonPath("$.slug").value("monsoon-driving-tips-2"));
        mvc.perform(put("/api/v1/blog/admin/guides/" + id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(edit.formatted(version)))
                .andExpect(status().isConflict());

        mvc.perform(delete("/api/v1/blog/admin/guides/" + id).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/blog/admin/guides/" + id).with(admin)).andExpect(status().isNotFound());
    }
}
