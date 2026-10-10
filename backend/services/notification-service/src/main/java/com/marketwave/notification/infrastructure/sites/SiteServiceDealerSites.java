package com.marketwave.notification.infrastructure.sites;

import com.marketwave.notification.application.port.DealerSites;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dealer websites from site-service over HTTP (an HTTP interface on a {@code @LoadBalanced}
 * RestClient). Called by the email job, never inside a transaction; answers are kept for ten
 * minutes, failures not at all.
 */
public class SiteServiceDealerSites implements DealerSites {

    private static final Duration KEEP_FOR = Duration.ofMinutes(10);

    @HttpExchange("/api/v1/sites")
    public interface SitesApi {

        record SiteAccounts(UUID storeId, String handle, String name, String logoUrl, String email, String primary,
                            boolean open, String signOff) {
        }

        @GetExchange("/{handle}/accounts")
        SiteAccounts accounts(@PathVariable String handle);
    }

    private record Kept(Optional<DealerSite> site, Instant until) {
    }

    private final SitesApi api;
    private final String urlTemplate;
    private final Clock clock;
    private final Map<String, Kept> kept = new ConcurrentHashMap<>();

    /** @param urlTemplate a site's address with {@code {handle}} in it, e.g. {@code https://{handle}.marketwave.lk} */
    public SiteServiceDealerSites(SitesApi api, String urlTemplate, Clock clock) {
        this.api = api;
        this.urlTemplate = urlTemplate;
        this.clock = clock;
    }

    @Override
    public Optional<DealerSite> find(String handle) {
        Instant now = clock.instant();
        Kept answer = kept.get(handle);
        if (answer != null && answer.until().isAfter(now)) {
            return answer.site();
        }
        Optional<DealerSite> site;
        try {
            SitesApi.SiteAccounts found = api.accounts(handle);
            site = Optional.of(new DealerSite(found.handle(), found.name(), found.logoUrl(), found.email(),
                    found.primary(), found.signOff()));
        } catch (HttpClientErrorException.NotFound e) {
            site = Optional.empty();
        }
        kept.put(handle, new Kept(site, now.plus(KEEP_FOR)));
        return site;
    }

    @Override
    public String urlOf(String handle) {
        return urlTemplate.replace("{handle}", handle);
    }
}
