package com.marketwave.notification.application.port;

import java.util.Optional;

/** Dealer websites, from site-service: how emails to a site's customers look, and where they link. */
public interface DealerSites {

    record DealerSite(String handle, String name, String logoUrl, String email, String primary, String signOff) {
    }

    /** Empty when there is no such site; fails if site-service can't be reached. */
    Optional<DealerSite> find(String handle);

    /** The site's own address (handles never change). */
    String urlOf(String handle);
}
