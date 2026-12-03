package com.marketwave.assistant.infrastructure.ai;

import com.marketwave.assistant.application.port.TextEmbedder;
import com.marketwave.commons.ai.AiGuard;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.List;
import java.util.Optional;

/**
 * Vectors from whichever embedding model is configured, the same one search uses (so the
 * dimensions match the column), every call guarded: without it, help is found by its words.
 */
public class SpringAiTextEmbedder implements TextEmbedder {

    private final EmbeddingModel model;
    private final AiGuard guard;
    private final String modelId;
    private final int dimensions;
    private final String queryPrefix;
    private final String documentPrefix;

    public SpringAiTextEmbedder(EmbeddingModel model, AiGuard guard, String modelId, int dimensions) {
        this.model = model;
        this.guard = guard;
        this.modelId = modelId;
        this.dimensions = dimensions;
        // nomic-embed-text is trained to embed questions and documents differently, and expects a prefix saying which.
        boolean nomic = modelId.contains("nomic-embed");
        this.queryPrefix = nomic ? "search_query: " : "";
        this.documentPrefix = nomic ? "search_document: " : "";
    }

    @Override
    public Optional<String> model() {
        return Optional.of(modelId);
    }

    @Override
    public Optional<float[]> embedQuery(String text) {
        return guard.call("assistant.embed-query", () -> checked(model.embed(queryPrefix + text)));
    }

    @Override
    public Optional<List<float[]>> embedDocuments(List<String> texts) {
        List<String> inputs = texts.stream().map(text -> documentPrefix + text).toList();
        return guard.callInBackground("assistant.embed-documents", () -> model.embed(inputs).stream().map(this::checked).toList());
    }

    private float[] checked(float[] vector) {
        if (vector.length != dimensions) {
            throw new IllegalStateException("The embedding model returned " + vector.length + " dimensions; the library stores "
                                            + dimensions + " (marketwave.ai.embedding-dimensions)");
        }
        return vector;
    }
}
