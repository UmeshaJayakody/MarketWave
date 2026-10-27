package com.marketwave.identity.application;

import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.UnauthorizedException;
import com.marketwave.identity.domain.RefreshToken;
import com.marketwave.identity.domain.RefreshTokenRepository;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Optional;

import static com.marketwave.identity.application.TestFixtures.CLOCK;
import static com.marketwave.identity.application.TestFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SessionServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokens;

    @Mock
    private UserRepository users;

    private SessionService sessions;
    private User user;

    @BeforeEach
    void setUp() {
        sessions = new SessionService(refreshTokens, users, TestFixtures.stubIssuer(), TestFixtures.properties(), CLOCK);
        user = TestFixtures.user();
    }

    private RefreshToken storedToken(String raw) {
        RefreshToken token = RefreshToken.startSession(user.getId(), SecureTokens.hash(raw),
                NOW.minus(Duration.ofDays(1)), Duration.ofDays(30), "Firefox", "10.0.0.1");
        when(refreshTokens.findByTokenHashForUpdate(SecureTokens.hash(raw))).thenReturn(Optional.of(token));
        return token;
    }

    @Test
    void startSessionStoresOnlyTheHashOfTheToken() {
        AuthResult result = sessions.startSession(user, new ClientInfo("Chrome", "1.1.1.1"));

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokens).save(saved.capture());
        assertThat(saved.getValue().getTokenHash()).isEqualTo(SecureTokens.hash(result.refreshToken()));
        assertThat(saved.getValue().getTokenHash()).isNotEqualTo(result.refreshToken());
        assertThat(result.refreshExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(30)));
    }

    @Nested
    class Refresh {

        @Test
        void aSessionOnlyWorksWhereItStarted() {
            storedToken("raw-1");
            User customer = User.registerCustomer(TestFixtures.COLOMBO.storeId(), "colombo-prestige", "h@example.com",
                    "{noop}x", "Hiruni", null, null, "LK", null);
            when(users.findById(user.getId())).thenReturn(Optional.of(customer));

            // A dealer site's session presented on MarketWave, or on another dealer's site.
            assertThatThrownBy(() -> sessions.refresh("raw-1", ClientInfo.UNKNOWN, null))
                    .hasFieldOrPropertyWithValue("code", "INVALID_REFRESH_TOKEN");
            assertThatThrownBy(() -> sessions.refresh("raw-1", ClientInfo.UNKNOWN, "kandy-hill"))
                    .hasFieldOrPropertyWithValue("code", "INVALID_REFRESH_TOKEN");
            verify(refreshTokens, never()).save(any());

            assertThat(sessions.refresh("raw-1", ClientInfo.UNKNOWN, "colombo-prestige").user().site())
                    .isEqualTo(TestFixtures.COLOMBO.storeId());
        }

        @Test
        void rotatesToANewTokenInTheSameSession() {
            RefreshToken presented = storedToken("raw-1");
            when(users.findById(user.getId())).thenReturn(Optional.of(user));

            AuthResult result = sessions.refresh("raw-1", ClientInfo.UNKNOWN, null);

            ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
            verify(refreshTokens).save(saved.capture());
            RefreshToken next = saved.getValue();
            assertThat(next.getFamilyId()).isEqualTo(presented.getFamilyId());
            assertThat(presented.isRevoked()).isTrue();
            assertThat(presented.getReplacedById()).isEqualTo(next.getId());
            assertThat(result.refreshToken()).isNotEqualTo("raw-1");
            assertThat(result.accessToken().value()).isEqualTo("access-" + user.getId());
        }

        @Test
        void reusingARotatedTokenRevokesTheWholeSession() {
            RefreshToken presented = storedToken("stolen");
            presented.markRotated(java.util.UUID.randomUUID(), NOW.minus(Duration.ofMinutes(5)));

            assertThatThrownBy(() -> sessions.refresh("stolen", ClientInfo.UNKNOWN, null))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasFieldOrPropertyWithValue("code", "REFRESH_TOKEN_REUSED");
            verify(refreshTokens).revokeFamily(presented.getFamilyId(), NOW);
            verify(refreshTokens, never()).save(any());
        }

        @Test
        void concurrentRefreshWithinGraceWindowIsAllowed() {
            RefreshToken presented = storedToken("raw-1");
            presented.markRotated(java.util.UUID.randomUUID(), NOW.minusSeconds(3));
            when(users.findById(user.getId())).thenReturn(Optional.of(user));

            AuthResult result = sessions.refresh("raw-1", ClientInfo.UNKNOWN, null);

            assertThat(result.refreshToken()).isNotBlank();
            verify(refreshTokens, never()).revokeFamily(any(), any());
        }

        @Test
        void unknownTokenIsRejected() {
            when(refreshTokens.findByTokenHashForUpdate(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> sessions.refresh("nope", ClientInfo.UNKNOWN, null))
                    .hasFieldOrPropertyWithValue("code", "INVALID_REFRESH_TOKEN");
        }

        @Test
        void missingCookieIsRejectedWithoutTouchingTheDatabase() {
            assertThatThrownBy(() -> sessions.refresh(null, ClientInfo.UNKNOWN, null))
                    .hasFieldOrPropertyWithValue("code", "REFRESH_TOKEN_MISSING");
            verify(refreshTokens, never()).findByTokenHashForUpdate(any());
        }

        @Test
        void suspendedUserLosesTheSession() {
            RefreshToken presented = storedToken("raw-1");
            user.suspend();
            when(users.findById(user.getId())).thenReturn(Optional.of(user));

            assertThatThrownBy(() -> sessions.refresh("raw-1", ClientInfo.UNKNOWN, null))
                    .isInstanceOf(ForbiddenException.class);
            verify(refreshTokens).revokeFamily(presented.getFamilyId(), NOW);
        }
    }
}
