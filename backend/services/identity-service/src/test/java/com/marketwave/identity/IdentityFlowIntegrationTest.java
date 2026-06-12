package com.marketwave.identity;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.identity.application.mail.IdentityMail;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end account flows against a real Postgres (Testcontainers) with Flyway migrations. */
@IntegrationTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
@RecordApplicationEvents
@TestPropertySource(properties = "spring.cloud.config.enabled=false")
class IdentityFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Autowired
    private JdbcClient jdbc;

    @MockitoBean
    private JavaMailSender mailSender;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void stubMail() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
    }

    private String uniqueEmail() {
        return "user-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private MvcResult register(String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"%s","password":"Colombo2026","firstName":"Nimal","lastName":"Silva",
                         "country":"LK","city":"Kandy","seller":true}""".formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private String accessToken(MvcResult result) throws Exception {
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        return body.get("accessToken").asString();
    }

    @Test
    void registerVerifyEmailAndReadProfile() throws Exception {
        String email = uniqueEmail();
        MvcResult registered = register(email);
        String token = accessToken(registered);

        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.roles.length()").value(2))
                .andExpect(jsonPath("$.settings.currency").value("LKR"));

        String link = applicationEvents.stream(IdentityMail.VerifyEmail.class)
                .filter(mail -> mail.to().equals(email))
                .findFirst().orElseThrow().link();
        String verificationToken = link.substring(link.indexOf("token=") + 6);

        mvc.perform(post("/api/v1/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + verificationToken + "\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + verificationToken + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_OR_EXPIRED_LINK"));

        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.emailVerified").value(true));

        Long outboxRows = jdbc.sql("""
                        SELECT count(*) FROM outbox_events
                        WHERE event_type IN ('UserRegistered', 'UserEmailVerified') AND payload->>'email' = :email""")
                .param("email", email).query(Long.class).single();
        assertThat(outboxRows).isEqualTo(2);
    }

    @Test
    void refreshRotatesAndReuseEndsTheSession() throws Exception {
        MvcResult registered = register(uniqueEmail());
        Cookie first = registered.getResponse().getCookie("mw_refresh");
        assertThat(first).isNotNull();

        MvcResult refreshed = mvc.perform(post("/api/v1/auth/refresh").cookie(first))
                .andExpect(status().isOk()).andReturn();
        Cookie second = refreshed.getResponse().getCookie("mw_refresh");
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        // The old token again: treated as stolen, so the whole session ends...
        mvc.perform(post("/api/v1/auth/refresh").cookie(first))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSED"));
        // ...including the token the legitimate client holds.
        mvc.perform(post("/api/v1/auth/refresh").cookie(second))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void repeatedWrongPasswordsLockTheAccount() throws Exception {
        String email = uniqueEmail();
        register(email);
        String wrong = "{\"email\":\"" + email + "\",\"password\":\"WrongPass99\"}";

        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Colombo2026\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void simultaneousSignInsToOneAccountAllSucceed() throws Exception {
        String email = uniqueEmail();
        register(email);
        String body = "{\"email\":\"" + email + "\",\"password\":\"Colombo2026\"}";
        int attempts = 6;
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(attempts)) {
            List<Future<Integer>> statuses = new ArrayList<>();
            for (int i = 0; i < attempts; i++) {
                statuses.add(pool.submit(() -> {
                    start.await();
                    return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                            .andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> status : statuses) {
                assertThat(status.get(30, TimeUnit.SECONDS)).isEqualTo(200);
            }
        }
    }

    @Test
    void simultaneousWrongPasswordsAreAllCounted() throws Exception {
        String email = uniqueEmail();
        register(email);
        String wrong = "{\"email\":\"" + email + "\",\"password\":\"WrongPass99\"}";
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(3)) {
            List<Future<Integer>> statuses = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                statuses.add(pool.submit(() -> {
                    start.await();
                    return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                            .andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> status : statuses) {
                assertThat(status.get(30, TimeUnit.SECONDS)).isEqualTo(401);
            }
        }
        assertThat(jdbc.sql("select failed_login_attempts from users where email = :email")
                .param("email", email).query(Integer.class).single()).isEqualTo(3);
    }

    @Test
    void bootstrapAdminCanSearchUsersButBuyersCannot() throws Exception {
        MvcResult admin = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@marketwave.test\",\"password\":\"Bootstrap-2026-test\"}"))
                .andExpect(status().isOk()).andReturn();
        String buyer = accessToken(register(uniqueEmail()));

        mvc.perform(get("/api/v1/admin/users").param("limit", "5").header("Authorization", "Bearer " + accessToken(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + buyer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void jwksIsPublicAndContainsTheSigningKey() throws Exception {
        mvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }
}
