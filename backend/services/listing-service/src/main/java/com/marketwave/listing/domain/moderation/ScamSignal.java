package com.marketwave.listing.domain.moderation;

/**
 * What the AI scam check made of an ad, gathered before moderation runs (the model is called
 * outside the transaction; the chain only reads the answer).
 */
public record ScamSignal(Risk risk, String reason) {

    public enum Risk { LOW, MEDIUM, HIGH }
}
