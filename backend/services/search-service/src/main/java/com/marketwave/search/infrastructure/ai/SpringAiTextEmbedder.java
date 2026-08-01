package com.marketwave.search.infrastructure.ai;

import com.marketwave.commons.ai.AiGuard;
import com.marketwave.search.application.port.TextEmbedder;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.List;
import java.util.Optional;

/**
 * Embeddings from whichever Spring AI model is configured (Ollama locally, an OpenAI-compatible
 * API in production), every call guarded: a slow or failing model only means keyword search.
 */
public class SpringAiTextEmbedder implements TextEmbedder {

    private final EmbeddingModel model;
    private final AiGuard guard;
    private final String modelId;
    private final int dimensions;
    private final Prefixes prefixes;

    /**
     * Some models are trained to embed queries and documents differently and expect a prefix
     * saying which (nomic-embed-text: "search_query: " and "search_document: ").
     */
    public record Prefixes(String query, String document) {

        static final Prefixes NONE = new Prefixes("", "");

        static Prefixes forModel(String modelId) {
            return modelId.contains("nomic-embed") ? new Prefixes("search_query: ", "search_document: ") : NONE;
        }
    }

    public SpringAiTextEmbedder(EmbeddingModel model, AiGuard guard, String modelId, int dimensions) {
        this.model = model;
        this.guard = guard;
        this.modelId = modelId;
        this.dimensions = dimensions;
        this.prefixes = Prefixes.forModel(modelId);
    }

    @Override
    public Optional<String> model() {
        return Optional.of(modelId);
    }

    @Override
    public Optional<float[]> embedQuery(String text) {
        return guard.call("search.embed-query", () -> checked(model.embed(prefixes.query() + text)));
    }

    @Override
    public Optional<List<float[]>> embedDocuments(List<String> texts) {
        List<String> inputs = texts.stream().map(text -> prefixes.document() + text).toList();
        return guard.callInBackground("search.embed-documents",
                () -> model.embed(inputs).stream().map(this::checked).toList());
    }

    /** A vector of the wrong size would not fit the column (or would compare as nonsense). */
    private float[] checked(float[] vector) {
        if (vector.length != dimensions) {
            throw new IllegalStateException("The embedding model returned " + vector.length + " dimensions; the index stores "
                                            + dimensions + " (marketwave.ai.embedding-dimensions)");
        }
        return vector;
    }
}
