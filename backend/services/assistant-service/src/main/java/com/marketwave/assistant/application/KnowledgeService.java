package com.marketwave.assistant.application;

import com.marketwave.assistant.application.port.ArticleSource;
import com.marketwave.assistant.application.port.KnowledgeStore;
import com.marketwave.assistant.application.port.TextEmbedder;
import com.marketwave.assistant.domain.Article;
import com.marketwave.assistant.domain.Chunker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the assistant can quote: MarketWave's help (shipped with the service, synced at start)
 * and published guides (kept up to date by site-service's events, and checked against
 * site-service at start in case events were missed). Pieces get their vectors in the
 * background; until then, and without an embedding model, they're found by their words.
 */
@Service
public class KnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);

    private final KnowledgeStore store;
    private final ArticleSource source;
    private final TextEmbedder embedder;
    private final Clock clock;

    public KnowledgeService(KnowledgeStore store, ArticleSource source, TextEmbedder embedder, Clock clock) {
        this.store = store;
        this.source = source;
        this.embedder = embedder;
        this.clock = clock;
    }

    public void syncHelp() {
        sync(Article.Source.HELP, source.help());
    }

    /**
     * Every published guide, as site-service has them now.
     *
     * @return false when site-service couldn't be reached (nothing changed)
     */
    public boolean reconcileGuides() {
        List<Article> guides;
        try {
            guides = source.publishedGuides();
        } catch (RuntimeException e) {
            log.warn("Couldn't read the published guides from site-service; trying again later: {}", e.toString());
            return false;
        }
        sync(Article.Source.GUIDE, guides);
        return true;
    }

    public void upsert(Article article) {
        store.replace(article, Chunker.split(article.title(), article.body()), clock.instant());
    }

    public void remove(String key) {
        store.remove(key);
    }

    /** Gives up to {@code batch} pieces their vectors; how many it did. */
    public int embedPending(int batch) {
        String model = embedder.model().orElse(null);
        if (model == null) {
            return 0;
        }
        List<KnowledgeStore.Pending> pending = store.unembedded(model, batch);
        if (pending.isEmpty()) {
            return 0;
        }
        List<float[]> vectors = embedder.embedDocuments(pending.stream().map(KnowledgeStore.Pending::content).toList())
                .orElse(List.of());
        if (vectors.size() != pending.size()) {
            return 0;
        }
        for (int i = 0; i < pending.size(); i++) {
            store.saveVector(pending.get(i).id(), vectors.get(i), model);
        }
        return pending.size();
    }

    public List<KnowledgeStore.Match> search(String question, int limit) {
        String model = embedder.model().orElse(null);
        float[] vector = model == null ? null : embedder.embedQuery(question).orElse(null);
        return store.search(question, vector, model, limit);
    }

    private void sync(Article.Source kind, List<Article> articles) {
        Set<String> current = new HashSet<>();
        int changed = 0;
        for (Article article : articles) {
            current.add(article.key());
            if (store.replace(article, Chunker.split(article.title(), article.body()), clock.instant())) {
                changed++;
            }
        }
        int removed = 0;
        for (String key : store.keys(kind)) {
            if (!current.contains(key)) {
                store.remove(key);
                removed++;
            }
        }
        if (changed > 0 || removed > 0) {
            log.info("Assistant knowledge ({}): {} articles updated, {} removed", kind, changed, removed);
        }
    }
}
