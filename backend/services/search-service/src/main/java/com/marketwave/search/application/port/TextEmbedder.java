package com.marketwave.search.application.port;

import java.util.List;
import java.util.Optional;

/**
 * Turns text into vectors for semantic search. Every call may come back empty (no model
 * configured, model down or slow): callers then search by keywords alone.
 */
public interface TextEmbedder {

    /**
     * The model making the vectors, e.g. "ollama:nomic-embed-text"; empty when there is none.
     * Vectors from different models are not comparable, so stored ones are tagged with it.
     */
    Optional<String> model();

    /** A searcher's query, while they wait. */
    Optional<float[]> embedQuery(String text);

    /** A batch of ad texts, from the background job; one vector per text, in order. */
    Optional<List<float[]>> embedDocuments(List<String> texts);
}
