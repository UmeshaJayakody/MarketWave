package com.marketwave.commons.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * How model calls are guarded. Model selection itself is Spring AI's
 * ({@code spring.ai.model.chat} / {@code spring.ai.model.embedding}: ollama, openai or none).
 *
 * @param timeout              how long an interactive call (a search, a button press) may take
 * @param backgroundTimeout    how long a background call (embedding a batch of ads) may take
 * @param maxConcurrentCalls   calls in flight per operation; more are turned away rather than queued
 * @param failureRateThreshold percentage of failed calls that opens the circuit
 * @param minimumCalls         calls before the failure rate counts
 * @param openFor              how long an open circuit refuses calls before trying again
 * @param embeddingDimensions  the size of stored vectors (the database column is created with it)
 */
@ConfigurationProperties("marketwave.ai")
public record AiProperties(
        @DefaultValue("4s") Duration timeout,
        @DefaultValue("60s") Duration backgroundTimeout,
        @DefaultValue("8") int maxConcurrentCalls,
        @DefaultValue("50") int failureRateThreshold,
        @DefaultValue("5") int minimumCalls,
        @DefaultValue("30s") Duration openFor,
        @DefaultValue("768") int embeddingDimensions) {
}
