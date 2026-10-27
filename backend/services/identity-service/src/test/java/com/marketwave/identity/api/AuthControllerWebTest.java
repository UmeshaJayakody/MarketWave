package com.marketwave.identity.api;

import com.marketwave.commons.core.error.UnauthorizedException;
import com.marketwave.commons.security.ResourceServerAutoConfiguration;
import com.marketwave.commons.web.WebAutoConfiguration;
import com.marketwave.identity.application.AuthResult;
import com.marketwave.identity.application.AuthenticationService;
import com.marketwave.identity.application.ClientInfo;
import com.marketwave.identity.application.EmailVerificationService;
import com.marketwave.identity.application.GoogleSignInService;
import com.marketwave.identity.application.PasswordService;
import com.marketwave.identity.application.RegistrationService;
import com.marketwave.identity.application.SessionService;
import com.marketwave.identity.application.TestFixtures;
import com.marketwave.identity.application.UserView;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.marketwave.identity.application.IdentityProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Duration;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web slice: HTTP contract of the auth endpoints (cookie attributes, validation, error shape) with services mocked. */
@WebMvcTest(AuthController.class)
@ImportAutoConfiguration({WebAutoConfiguration.class, ResourceServerAutoConfiguration.class})
@Import({RefreshCookies.class, AuthControllerWebTest.Config.class})
@TestPropertySource(properties = "spring.cloud.config.enabled=false")
class AuthControllerWebTest {

    @TestConfiguration
    @EnableConfigurationProperties(IdentityProperties.class)
    static class Config {

        @Bean
        Clock clock() {
            return TestFixtures.CLOCK;
        }
    }

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RegistrationService registration;
    @MockitoBean
    private AuthenticationService authentication;
    @MockitoBean
    private GoogleSignInService googleSignIn;
    @MockitoBean
    private SessionService sessions;
    @MockitoBean
    private EmailVerificationService emailVerification;
    @MockitoBean
    private PasswordService passwords;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private AuthResult result() {
        var user = TestFixtures.user();
        return new AuthResult(TestFixtures.stubIssuer().issue(user), "raw-refresh-token",
                TestFixtures.NOW.plus(Duration.ofDays(30)), UserView.of(user));
    }

    @Test
    void loginSetsHardenedRefreshCookieAndKeepsTokenOutOfTheBody() throws Exception {
        when(authentication.login(eq("rajiv@example.com"), eq("Colombo2026"), any(ClientInfo.class), isNull()))
                .thenReturn(result());

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"rajiv@example.com\",\"password\":\"Colombo2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("rajiv@example.com"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("mw_refresh=raw-refresh-token"),
                        containsString("HttpOnly"),
                        containsString("SameSite=Strict"),
                        containsString("Path=/api/v1/auth"),
                        containsString("Max-Age=2592000"))));
    }

    @Test
    void refreshReadsTheCookie() throws Exception {
        when(sessions.refresh(eq("raw-refresh-token"), any(ClientInfo.class), isNull())).thenReturn(result());

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("mw_refresh", "raw-refresh-token")))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", containsString("mw_refresh=raw-refresh-token")));
    }

    @Test
    void failedRefreshIsAProblem401() throws Exception {
        when(sessions.refresh(any(), any(), any())).thenThrow(new UnauthorizedException("REFRESH_TOKEN_MISSING", "Sign in"));

        mvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_MISSING"));
    }

    @Test
    void logoutClearsTheCookie() throws Exception {
        mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("mw_refresh", "raw-refresh-token")))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", allOf(containsString("mw_refresh="), containsString("Max-Age=0"))));
        verify(sessions).endSession("raw-refresh-token");
    }

    @Test
    void invalidRegistrationListsFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"short\",\"firstName\":\"\",\"country\":\"LKA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", org.hamcrest.Matchers.hasItems(
                        "email", "password", "firstName", "country")));
    }

    @Test
    void forgotPasswordAnswersTheSameForAnyEmail() throws Exception {
        mvc.perform(post("/api/v1/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void changingPasswordRequiresAnAccessToken() throws Exception {
        mvc.perform(post("/api/v1/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"a\",\"newPassword\":\"Colombo2027\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", not(containsString("error"))));
    }
}
