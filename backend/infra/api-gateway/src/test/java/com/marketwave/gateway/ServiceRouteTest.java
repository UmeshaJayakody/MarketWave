package com.marketwave.gateway;

import com.marketwave.gateway.routing.ServiceRoute;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceRouteTest {

    private final PathPatternParser parser = new PathPatternParser();

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "/api/v1/auth/login, IDENTITY_CREDENTIALS",
            "/api/v1/auth/register, IDENTITY_CREDENTIALS",
            "/api/v1/auth/password, IDENTITY_CREDENTIALS",
            "/api/v1/auth/refresh, IDENTITY",
            "/api/v1/auth/sessions, IDENTITY",
            "/api/v1/auth/sessions/0190a1b2, IDENTITY",
            "/api/v1/me, IDENTITY",
            "/api/v1/me/settings, IDENTITY",
            "/.well-known/jwks.json, IDENTITY",
            "/api/v1/ads/123, LISTING",
            "/api/v1/search/ads, SEARCH",
            "/api/v1/compare/toyota-aqua-2017-ab12cd/honda-fit-2018-ef34ab, SEARCH",
            "/api/v1/sites/resolve, SITE",
            "/api/v1/blog/guides, SITE",
            "/api/v1/blog/admin/guides/media, SITE",
            "/api/v1/chat/conversations, CHAT",
            "/api/v1/payments/abc, COMMERCE",
            "/api/v1/notifications, NOTIFICATION",
            "/api/v1/stations, STATION",
            "/api/v1/stations/lanka-auto-care-kandy-a1b2c3/reviews, STATION",
            "/api/v1/stations/bookings/mine, STATION",
            "/api/v1/rentals/vehicles, RENTAL",
            "/api/v1/rentals/bookings/hosting, RENTAL",
            "/api/v1/assistant/messages, ASSISTANT",
            "/api/v1/assistant/conversations/0b7e2d1a-1c3f-4d5e-8f90-a1b2c3d4e5f6, ASSISTANT",
    })
    void everyPathBelongsToExactlyOneRoute(String path, ServiceRoute expected) {
        List<ServiceRoute> owners = Arrays.stream(ServiceRoute.values()).filter(route -> matches(route, path)).toList();

        assertThat(owners).containsExactly(expected);
    }

    @ParameterizedTest
    @CsvSource({"IDENTITY_CREDENTIALS, true", "IDENTITY, false", "LISTING, false"})
    void onlyCredentialEndpointsUseTheStrictLimit(ServiceRoute route, boolean strict) {
        assertThat(route.isAuthSensitive()).isEqualTo(strict);
    }

    @ParameterizedTest
    @CsvSource({"ASSISTANT, true", "SEARCH, false", "CHAT, false"})
    void onlyTheAssistantStreams(ServiceRoute route, boolean streaming) {
        assertThat(route.isStreaming()).isEqualTo(streaming);
    }

    private boolean matches(ServiceRoute route, String path) {
        return route.paths().stream()
                .map(parser::parse)
                .anyMatch(pattern -> pattern.matches(PathContainer.parsePath(path)));
    }
}
