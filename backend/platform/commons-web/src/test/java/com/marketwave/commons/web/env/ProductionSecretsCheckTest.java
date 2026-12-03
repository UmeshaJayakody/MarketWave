package com.marketwave.commons.web.env;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecretsCheckTest {

    private final ProductionSecretsCheck check = new ProductionSecretsCheck();

    @Test
    void developmentSecretsAreFineAnywhereButProduction() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.datasource.password", "listing_secret")
                .withProperty("marketwave.identity.refresh-cookie.secure", "false");
        check.postProcessEnvironment(environment, null);
    }

    @Test
    void productionRefusesThemAndSaysWhich() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.datasource.password", "listing_secret")
                .withProperty("spring.data.redis.password", "mw_redis_secret")
                .withProperty("marketwave.identity.keys.encryption-secret", "dev-only-key-encryption-secret-change-me")
                .withProperty("marketwave.identity.bootstrap-admin.password", "MarketWave-2026-dev")
                .withProperty("marketwave.site.revalidate-secret", "dev-revalidate-secret")
                .withProperty("marketwave.commerce.gateway", "MOCK")
                .withProperty("marketwave.identity.refresh-cookie.secure", "false");
        environment.setActiveProfiles("prod");

        assertThat(ProductionSecretsCheck.problems(environment)).containsExactly(
                "spring.datasource.password has its development value",
                "spring.data.redis.password has its development value",
                "marketwave.identity.keys.encryption-secret has its development value",
                "marketwave.identity.bootstrap-admin.password has its development value",
                "marketwave.site.revalidate-secret has its development value",
                "marketwave.commerce.gateway is MOCK (slots would be granted without payment)",
                "marketwave.identity.refresh-cookie.secure is false (the session cookie would travel over plain HTTP)");
        assertThatThrownBy(() -> check.postProcessEnvironment(environment, null))
                .isInstanceOf(IllegalStateException.class).hasMessageStartingWith("Refusing to start in production");
    }

    @Test
    void realSecretsStart() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.datasource.password", "Gx7!pQ2vL9#kW4zR")
                .withProperty("spring.data.redis.password", "a3f9c1e8b7d24c6f")
                .withProperty("marketwave.identity.refresh-cookie.secure", "true");
        environment.setActiveProfiles("prod");

        assertThat(ProductionSecretsCheck.problems(environment)).isEmpty();
    }
}
