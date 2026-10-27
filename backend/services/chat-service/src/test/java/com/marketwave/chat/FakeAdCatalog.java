package com.marketwave.chat;

import com.marketwave.chat.application.port.AdCatalog;
import com.marketwave.commons.core.error.DependencyUnavailableException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Stands in for listing-service: tests add the ads buyers may ask about. */
public class FakeAdCatalog implements AdCatalog {

    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {
        @Bean
        @Primary
        FakeAdCatalog fakeAdCatalog() {
            return new FakeAdCatalog();
        }
    }

    private final Map<UUID, ChatableAd> ads = new ConcurrentHashMap<>();
    private volatile boolean down;

    public ChatableAd add(UUID ownerId, String sellerName, UUID storeId, String status) {
        UUID id = UUID.randomUUID();
        ChatableAd ad = new ChatableAd(id, "toyota-aqua-2017-" + id.toString().substring(0, 6), status,
                "Toyota Aqua 2017 G grade", ownerId, storeId, sellerName, "http://localhost:9000/media/thumb.webp",
                new BigDecimal("6750000.00"), "LKR");
        ads.put(id, ad);
        return ad;
    }

    public ChatableAd add(UUID ownerId) {
        return add(ownerId, "Kamal", null, "ACTIVE");
    }

    public void setDown(boolean down) {
        this.down = down;
    }

    @Override
    public Optional<ChatableAd> find(UUID adId) {
        if (down) {
            throw new DependencyUnavailableException("LISTING_UNAVAILABLE", "Messaging is unavailable for a moment.");
        }
        return Optional.ofNullable(ads.get(adId));
    }
}
