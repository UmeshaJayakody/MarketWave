package com.marketwave.gateway;

import com.marketwave.gateway.routing.ServiceRoute;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceRouteTest {

    private final PathPatternParser parser = new PathPatternParser();

    @Test
    void everyPathBelongsToExactlyOneService() {
        List<String> samples = List.of(
                "/api/v1/auth/login", "/api/v1/ads/123", "/api/v1/search/ads", "/api/v1/sites/resolve",
                "/api/v1/chat/conversations", "/api/v1/payments/abc", "/api/v1/notifications", "/api/v1/me/settings");

        for (String path : samples) {
            long owners = Arrays.stream(ServiceRoute.values()).filter(route -> matches(route, path)).count();
            assertThat(owners).as("services owning %s", path).isEqualTo(1);
        }
    }

    @Test
    void onlyIdentityRoutesUseTheStrictAuthLimit() {
        assertThat(Arrays.stream(ServiceRoute.values()).filter(ServiceRoute::isAuthSensitive))
                .containsExactly(ServiceRoute.IDENTITY);
    }

    private boolean matches(ServiceRoute route, String path) {
        return route.paths().stream()
                .map(parser::parse)
                .anyMatch((PathPattern pattern) -> pattern.matches(PathContainer.parsePath(path)));
    }
}
