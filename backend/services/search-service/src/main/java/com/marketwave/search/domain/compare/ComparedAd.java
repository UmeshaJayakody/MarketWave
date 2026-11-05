package com.marketwave.search.domain.compare;

import com.marketwave.search.domain.AdDocument;

import java.time.Instant;

/**
 * An ad as a comparison reads it: its details from the read model, whether it's still for sale
 * (a sold or removed ad keeps its last details), and the time of the last event about it, which
 * tells a stored write-up whether the ad has changed since.
 */
public record ComparedAd(AdDocument document, boolean live, Instant sourceEventAt) {
}
