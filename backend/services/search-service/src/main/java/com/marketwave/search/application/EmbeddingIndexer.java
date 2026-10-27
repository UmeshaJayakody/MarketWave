package com.marketwave.search.application;

import com.marketwave.search.application.port.AdDocumentStore;
import com.marketwave.search.application.port.AdDocumentStore.PendingEmbedding;
import com.marketwave.search.application.port.TextEmbedder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * Gives live ads their vectors, in batches, outside any request or event transaction: the
 * projection only records the text to embed, so a slow or absent model never holds up
 * indexing, and ads are searchable by keywords in the meantime. Works for new ads, edited
 * ones (an edit clears the vector) and, after a model change, all of them.
 */
@Service
public class EmbeddingIndexer {

    private final AdDocumentStore store;
    private final TextEmbedder embedder;
    private final Clock clock;

    public EmbeddingIndexer(AdDocumentStore store, TextEmbedder embedder, Clock clock) {
        this.store = store;
        this.embedder = embedder;
        this.clock = clock;
    }

    /** Embeds up to {@code maxBatches} batches; returns how many ads got a vector. */
    public int embedPending(int batchSize, int maxBatches) {
        Optional<String> model = embedder.model();
        if (model.isEmpty()) {
            return 0;
        }
        int stored = 0;
        for (int round = 0; round < maxBatches; round++) {
            List<PendingEmbedding> batch = store.pendingEmbeddings(model.get(), batchSize);
            if (batch.isEmpty()) {
                break;
            }
            Optional<List<float[]>> vectors = embedder.embedDocuments(batch.stream().map(PendingEmbedding::input).toList());
            if (vectors.isEmpty() || vectors.get().size() != batch.size()) {
                break;      // the model is unavailable: the next run tries again
            }
            for (int i = 0; i < batch.size(); i++) {
                PendingEmbedding pending = batch.get(i);
                if (store.storeEmbedding(pending.adId(), pending.input(), vectors.get().get(i), model.get(), clock.instant())) {
                    stored++;
                }
            }
            if (batch.size() < batchSize) {
                break;
            }
        }
        return stored;
    }
}
