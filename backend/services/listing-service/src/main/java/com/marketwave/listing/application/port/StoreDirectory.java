package com.marketwave.listing.application.port;

import java.util.Optional;
import java.util.UUID;

/** The local copy of dealer stores (see V3__store_directory.sql). */
public interface StoreDirectory {

    record StoreRef(UUID id, String handle, String name, String logoUrl, String city) {
    }

    /** Owners and managers post ads for a store; editors only work on its website. */
    boolean canPostAds(UUID storeId, UUID userId);

    Optional<StoreRef> find(UUID storeId);

    void saveStore(StoreRef store);

    void saveMember(UUID storeId, UUID userId, String role);
}
