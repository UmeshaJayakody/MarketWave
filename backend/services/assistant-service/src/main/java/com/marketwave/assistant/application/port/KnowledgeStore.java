package com.marketwave.assistant.application.port;

import com.marketwave.assistant.domain.Article;
import com.marketwave.assistant.domain.Chunker;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** The help articles and guides the assistant quotes, in pieces, searchable by words and by meaning. */
public interface KnowledgeStore {

    record Pending(long id, String content) {
    }

    record Match(String title, String href, String heading, String content) {
    }

    /**
     * Replaces an article's pieces. Pieces whose text didn't change keep their vectors.
     *
     * @return whether anything changed
     */
    boolean replace(Article article, List<Chunker.Piece> pieces, Instant now);

    void remove(String key);

    /** The keys of every stored article from that source ("help:posting-ads"...). */
    Set<String> keys(Article.Source source);

    /** Pieces without a vector from {@code model}. */
    List<Pending> unembedded(String model, int limit);

    void saveVector(long id, float[] vector, String model);

    /**
     * The best pieces for a question: by words, and by meaning when {@code vector} is given
     * (ranked together); one piece per article at most.
     */
    List<Match> search(String question, float[] vector, String model, int limit);
}
