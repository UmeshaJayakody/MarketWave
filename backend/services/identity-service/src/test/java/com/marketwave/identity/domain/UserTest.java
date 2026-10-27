package com.marketwave.identity.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserTest {

    private final Instant now = Instant.parse("2026-05-27T10:00:00Z");

    private User newUser() {
        return User.register("  Rajiv@Example.COM ", "{bcrypt}hash", "Rajiv", "Perera", "+94 77 100 2000",
                "lk", "Colombo", false);
    }

    @Test
    void registrationNormalizesEmailAndDefaultsCurrencyFromCountry() {
        User user = newUser();

        assertThat(user.getEmail()).isEqualTo("rajiv@example.com");
        assertThat(user.getCountry()).isEqualTo("LK");
        assertThat(user.getSettings().currency()).isEqualTo("LKR");
        assertThat(user.getRoles()).containsExactly(Role.BUYER);
        assertThat(user.isEmailVerified()).isFalse();
        assertThat(user.displayName()).isEqualTo("Rajiv Perera");
    }

    @Test
    void sellersAreAlsoBuyers() {
        User seller = User.register("s@example.com", "h", "Sam", null, null, "LK", null, true);

        assertThat(seller.getRoles()).containsExactlyInAnyOrder(Role.BUYER, Role.SELLER);
    }

    @Nested
    class Lockout {

        @Test
        void locksAfterMaxFailedAttempts() {
            User user = newUser();
            for (int i = 0; i < 4; i++) {
                user.recordFailedLogin(now, 5, Duration.ofMinutes(15));
            }
            assertThat(user.isLocked(now)).isFalse();

            user.recordFailedLogin(now, 5, Duration.ofMinutes(15));

            assertThat(user.isLocked(now)).isTrue();
            assertThat(user.isLocked(now.plus(Duration.ofMinutes(16)))).isFalse();
        }

        @Test
        void successfulLoginClearsFailures() {
            User user = newUser();
            user.recordFailedLogin(now, 5, Duration.ofMinutes(15));

            user.recordSuccessfulLogin(now);

            assertThat(user.getFailedLoginAttempts()).isZero();
            assertThat(user.getLastLoginAt()).isEqualTo(now);
        }
    }

    @Nested
    class Roles {

        @Test
        void becomingSellerIsIdempotent() {
            User user = newUser();

            assertThat(user.becomeSeller()).isTrue();
            assertThat(user.becomeSeller()).isFalse();
            assertThat(user.hasRole(Role.SELLER)).isTrue();
        }

        @Test
        void replacingRolesAlwaysKeepsBuyer() {
            User user = newUser();

            user.replaceRoles(EnumSet.of(Role.MODERATOR));

            assertThat(user.getRoles()).containsExactlyInAnyOrder(Role.MODERATOR, Role.BUYER);
        }

        @Test
        void rolesCannotBeEmpty() {
            assertThatThrownBy(() -> newUser().replaceRoles(Set.of()))
                    .isInstanceOf(BusinessRuleException.class);
        }
    }

    @Test
    void suspendAndReactivateEnforceTransitions() {
        User user = newUser();

        user.suspend();
        assertThat(user.isActive()).isFalse();
        assertThatThrownBy(user::suspend).isInstanceOf(BusinessRuleException.class);

        user.reactivate();
        assertThat(user.isActive()).isTrue();
        assertThatThrownBy(user::reactivate).isInstanceOf(BusinessRuleException.class);
    }

    @Nested
    class DealerWebsiteCustomers {

        private final java.util.UUID store = java.util.UUID.randomUUID();

        private User customer() {
            return User.registerCustomer(store, "colombo-prestige", "Hiruni@Example.com", "{bcrypt}hash", "Hiruni",
                    null, "077 555 1212", "LK", "Colombo");
        }

        @Test
        void aCustomerBelongsToOneSiteAndIsOnlyACustomer() {
            User customer = customer();

            assertThat(customer.isCustomer()).isTrue();
            assertThat(customer.getSiteId()).isEqualTo(store);
            assertThat(customer.getSiteHandle()).isEqualTo("colombo-prestige");
            assertThat(customer.getEmail()).isEqualTo("hiruni@example.com");
            assertThat(customer.getRoles()).containsExactly(Role.CUSTOMER);
            assertThat(newUser().isCustomer()).isFalse();
        }

        @Test
        void aCustomerCanNotStartSellingOrBeGivenMarketWaveRoles() {
            User customer = customer();

            assertThatThrownBy(customer::becomeSeller)
                    .hasFieldOrPropertyWithValue("code", "WEBSITE_ACCOUNT");
            assertThatThrownBy(() -> customer.replaceRoles(EnumSet.of(Role.ADMIN)))
                    .hasFieldOrPropertyWithValue("code", "WEBSITE_ACCOUNT");
        }

        @Test
        void noMarketWaveAccountIsMadeACustomer() {
            assertThatThrownBy(() -> newUser().replaceRoles(EnumSet.of(Role.CUSTOMER)))
                    .hasFieldOrPropertyWithValue("code", "CUSTOMER_ROLE");
            assertThat(Role.marketplace()).doesNotContain(Role.CUSTOMER);
        }
    }
}
