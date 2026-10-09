package com.marketwave.commons.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RolesJwtAuthenticationConverterTest {

    private final RolesJwtAuthenticationConverter converter = new RolesJwtAuthenticationConverter("roles");
    private final UUID userId = UUID.randomUUID();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void mapsRolesClaimToRoleAuthorities() {
        AbstractAuthenticationToken token = converter.convert(jwt(List.of("BUYER", "SELLER")));

        assertThat(token.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_BUYER", "ROLE_SELLER");
        assertThat(token.getName()).isEqualTo(userId.toString());
    }

    @Test
    void missingRolesClaimMeansNoAuthorities() {
        AbstractAuthenticationToken token = converter.convert(jwt(null));

        assertThat(token.getAuthorities()).isEmpty();
    }

    @Test
    void currentUserIsReadFromSecurityContext() {
        SecurityContextHolder.getContext().setAuthentication(converter.convert(jwt(List.of("ADMIN"))));

        AuthenticatedUser user = CurrentUsers.require();

        assertThat(user.id()).isEqualTo(userId);
        assertThat(user.email()).isEqualTo("rajiv@example.com");
        assertThat(user.isAdmin()).isTrue();
        assertThat(user.isStaff()).isTrue();
    }

    @Test
    void aDealerWebsitesCustomerCarriesTheirStore() {
        UUID store = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "RS256").subject(userId.toString())
                .claim("roles", List.of("CUSTOMER")).claim("site", store.toString())
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(900)).build();

        AuthenticatedUser customer = CurrentUsers.fromJwt(jwt);

        assertThat(customer.isCustomer()).isTrue();
        assertThat(customer.site()).isEqualTo(store);
        assertThat(customer.mayUseStore(store)).isTrue();
        assertThat(customer.mayUseStore(UUID.randomUUID())).isFalse();
        assertThat(converter.convert(jwt).getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_CUSTOMER");
    }

    @Test
    void aMarketWaveAccountMayUseAnyStore() {
        AuthenticatedUser user = CurrentUsers.fromJwt(jwt(List.of("BUYER")));

        assertThat(user.isCustomer()).isFalse();
        assertThat(user.mayUseStore(UUID.randomUUID())).isTrue();
    }

    @Test
    void customerPathsNameAMethodOrNone() {
        assertThat(ResourceServerAutoConfiguration.CustomerPath.parse("POST /api/v1/preorders"))
                .isEqualTo(new ResourceServerAutoConfiguration.CustomerPath(HttpMethod.POST, "/api/v1/preorders"));
        assertThat(ResourceServerAutoConfiguration.CustomerPath.parse(" /api/v1/notifications/** "))
                .isEqualTo(new ResourceServerAutoConfiguration.CustomerPath(null, "/api/v1/notifications/**"));
    }

    @Test
    void anonymousCallerHasNoCurrentUser() {
        assertThat(CurrentUsers.current()).isEmpty();
    }

    private Jwt jwt(List<String> roles) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("email", "rajiv@example.com")
                .claim("name", "Rajiv Perera")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900));
        if (roles != null) {
            builder.claim("roles", roles);
        }
        return builder.build();
    }
}
