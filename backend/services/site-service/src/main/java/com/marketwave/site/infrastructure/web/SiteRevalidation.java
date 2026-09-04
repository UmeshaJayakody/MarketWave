package com.marketwave.site.infrastructure.web;

import com.marketwave.site.application.GuideChanged;
import com.marketwave.site.application.SiteChanged;
import com.marketwave.site.application.SiteService;
import com.marketwave.site.application.port.ResultCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * After a change to what visitors see is committed: drop the cached site here, then ask the
 * frontend to re-render that dealer's pages (Next.js cache tags). Both steps happen only
 * after commit, so nobody re-caches the old version from an uncommitted transaction.
 * If the frontend cannot be reached, its own short cache lifetime still brings the change in.
 */
@Component
public class SiteRevalidation {

    private static final Logger log = LoggerFactory.getLogger(SiteRevalidation.class);

    private final ResultCache cache;
    private final RestClient frontend;
    private final String revalidateUrl;
    private final String secret;

    public SiteRevalidation(ResultCache cache, RestClient.Builder builder,
                            @Value("${marketwave.site.revalidate-url:}") String revalidateUrl,
                            @Value("${marketwave.site.revalidate-secret:}") String secret) {
        this.cache = cache;
        // A best-effort nudge: short timeouts, on a copy so the shared builder is untouched.
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(2));
        timeouts.setReadTimeout(Duration.ofSeconds(5));
        this.frontend = builder.clone().requestFactory(timeouts).build();
        this.revalidateUrl = revalidateUrl;
        this.secret = secret;
    }

    @TransactionalEventListener
    public void evict(SiteChanged change) {
        cache.evict(SiteService.cacheKey(change.handle()));
    }

    @Async
    @TransactionalEventListener
    public void revalidate(SiteChanged change) {
        revalidate(List.of("site:" + change.handle().toLowerCase()), "site " + change.handle());
    }

    /** Reviews & guides are cached under one tag: any change re-renders the guide pages. */
    @Async
    @TransactionalEventListener
    public void revalidate(GuideChanged change) {
        revalidate(List.of("guides"), "guide " + change.slug());
    }

    private void revalidate(List<String> tags, String what) {
        if (revalidateUrl.isBlank()) {
            return;
        }
        try {
            frontend.post().uri(revalidateUrl)
                    .header("x-revalidate-secret", secret)
                    .body(Map.of("tags", tags))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Could not ask the frontend to refresh {}: {}", what, e.toString());
        }
    }
}
