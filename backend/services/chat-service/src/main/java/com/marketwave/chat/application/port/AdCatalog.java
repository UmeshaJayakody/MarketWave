package com.marketwave.chat.application.port;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/** Looks up the ad a buyer wants to ask about (listing-service owns ads). */
public interface AdCatalog {

    /**
     * @param sellerName the name the buyer will see: the store's for a dealer's ad, else the seller's
     */
    record ChatableAd(UUID id, String slug, String status, String title, UUID ownerId, UUID storeId, String sellerName,
                      String imageUrl, BigDecimal price, String currency) {

        public boolean isLive() {
            return "ACTIVE".equals(status);
        }
    }

    /**
     * Empty when the ad does not exist or is not public. Throws
     * {@link com.marketwave.commons.core.error.DependencyUnavailableException} when listing-service
     * cannot answer.
     */
    Optional<ChatableAd> find(UUID adId);
}
