package com.marketwave.identity.application;

import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.UnauthorizedException;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static com.marketwave.identity.application.TestFixtures.CLOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    private static final String DUMMY = "{bcrypt}dummy";

    @Mock
    private UserRepository users;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private SessionService sessions;

    private AuthenticationService authentication;
    private User user;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenReturn(DUMMY);
        authentication = new AuthenticationService(users, passwordEncoder, sessions, TestFixtures.properties(), CLOCK);
        user = TestFixtures.user();
    }

    @Test
    void unknownEmailStillPaysForAHashComparison() {
        when(users.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authentication.login("Ghost@Example.com", "whatever1", ClientInfo.UNKNOWN))
                .isInstanceOf(UnauthorizedException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_CREDENTIALS");
        verify(passwordEncoder).matches("whatever1", DUMMY);
    }

    @Test
    void wrongPasswordCountsAFailedAttempt() {
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-pass1", user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> authentication.login(user.getEmail(), "wrong-pass1", ClientInfo.UNKNOWN))
                .hasFieldOrPropertyWithValue("code", "INVALID_CREDENTIALS");
        assertThat(user.getFailedLoginAttempts()).isEqualTo(1);
    }

    @Test
    void fifthFailureLocksAndLockedAccountIsRefusedEvenWithTheRightPassword() {
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(eq("wrong-pass1"), anyString())).thenReturn(false);
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> authentication.login(user.getEmail(), "wrong-pass1", ClientInfo.UNKNOWN));
        }

        assertThatThrownBy(() -> authentication.login(user.getEmail(), "Colombo2026", ClientInfo.UNKNOWN))
                .hasFieldOrPropertyWithValue("code", "ACCOUNT_LOCKED");
        verify(sessions, never()).startSession(any(), any());
    }

    @Test
    void suspendedUserWithCorrectPasswordIsForbidden() {
        user.suspend();
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Colombo2026", user.getPasswordHash())).thenReturn(true);

        assertThatThrownBy(() -> authentication.login(user.getEmail(), "Colombo2026", ClientInfo.UNKNOWN))
                .isInstanceOf(ForbiddenException.class)
                .hasFieldOrPropertyWithValue("code", "ACCOUNT_SUSPENDED");
    }

    @Test
    void successfulLoginStartsASession() {
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Colombo2026", user.getPasswordHash())).thenReturn(true);

        authentication.login(user.getEmail(), "Colombo2026", ClientInfo.UNKNOWN);

        verify(sessions).startSession(user, ClientInfo.UNKNOWN);
        assertThat(user.getLastLoginAt()).isEqualTo(TestFixtures.NOW);
    }
}
