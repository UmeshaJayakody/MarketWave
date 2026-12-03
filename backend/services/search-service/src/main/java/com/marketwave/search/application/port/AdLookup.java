package com.marketwave.search.application.port;

import com.marketwave.search.domain.compare.ComparedAd;

import java.util.Optional;
import java.util.UUID;

/** Reads ads for comparisons, sold and removed ones too: by slug for the page, by ID for the write-up. */
public interface AdLookup {

    Optional<ComparedAd> bySlug(String slug);

    Optional<ComparedAd> byId(UUID adId);
}
