package com.marketwave.listing.application.port;

import com.marketwave.listing.domain.moderation.ScamSignal;

import java.math.BigDecimal;
import java.util.Optional;

/** Reads an ad for signs of fraud with a language model; empty when there is none or it failed. */
public interface ScamScreen {

    record AdText(String title, String description, String vehicle, BigDecimal price, String currency) {
    }

    Optional<ScamSignal> assess(AdText ad);
}
