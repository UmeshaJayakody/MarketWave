package com.marketwave.assistant.application.port;

import java.util.List;
import java.util.Optional;

/** Vectors for searching by meaning; empty when no embedding model is configured or it fails. */
public interface TextEmbedder {

    Optional<String> model();

    Optional<float[]> embedQuery(String text);

    Optional<List<float[]>> embedDocuments(List<String> texts);
}
