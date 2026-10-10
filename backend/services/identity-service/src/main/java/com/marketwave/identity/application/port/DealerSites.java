package com.marketwave.identity.application.port;

import java.util.Optional;
import java.util.UUID;

/** Dealer websites, from site-service: whose site a customer account belongs to, and how its emails look. */
public interface DealerSites {

    /**
     * @param storeId the dealer's store, which owns the site's customer accounts
     * @param handle  the site's address ({handle}.<root domain>)
     * @param open    published, with customer accounts switched on
     * @param url     the site's own address, for links in emails
     */
    record DealerSite(UUID storeId, String handle, String name, String logoUrl, String email, String primary,
                      boolean open, String signOff, String url) {
    }

    /** Empty when there is no such site; fails if site-service can't be reached. */
    Optional<DealerSite> find(String handle);

    /** The site's own address, without asking site-service (handles never change). */
    String urlOf(String handle);
}
