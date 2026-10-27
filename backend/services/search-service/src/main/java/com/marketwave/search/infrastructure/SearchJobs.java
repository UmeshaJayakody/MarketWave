package com.marketwave.search.infrastructure;

import com.marketwave.search.application.EmbeddingIndexer;
import com.marketwave.search.application.port.AdDocumentStore;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/** Housekeeping, run by one replica at a time (ShedLock). */
@Component
public class SearchJobs {

    private static final Logger log = LoggerFactory.getLogger(SearchJobs.class);

    /**
     * Tombstones only need to outlive any realistic redelivery of an older event. Kafka keeps
     * the listing topic for 7 days, so after 30 nothing older can still arrive.
     */
    static final Duration TOMBSTONE_RETENTION = Duration.ofDays(30);

    private final AdDocumentStore store;
    private final EmbeddingIndexer embeddings;
    private final Clock clock;
    private final boolean embeddingEnabled;
    private final int embedBatchSize;

    public SearchJobs(AdDocumentStore store, EmbeddingIndexer embeddings, Clock clock,
                      @Value("${marketwave.search.semantic.embed-enabled:true}") boolean embeddingEnabled,
                      @Value("${marketwave.search.semantic.embed-batch-size:32}") int embedBatchSize) {
        this.store = store;
        this.embeddings = embeddings;
        this.clock = clock;
        this.embeddingEnabled = embeddingEnabled;
        this.embedBatchSize = embedBatchSize;
    }

    /** Gives new and edited ads their vectors (does nothing without an embedding model). */
    @Scheduled(fixedDelayString = "${marketwave.search.semantic.embed-interval:PT10S}", initialDelayString = "PT20S")
    @SchedulerLock(name = "embed-search-documents", lockAtMostFor = "PT10M")
    public void embedPending() {
        if (!embeddingEnabled) {
            return;
        }
        int embedded = embeddings.embedPending(embedBatchSize, 20);
        if (embedded > 0) {
            log.info("Embedded {} ads for semantic search", embedded);
        }
    }

    @Scheduled(cron = "${marketwave.search.purge-cron:0 30 3 * * *}")
    @SchedulerLock(name = "purge-search-tombstones", lockAtMostFor = "PT10M")
    public void purgeTombstones() {
        int purged = store.purgeTombstones(clock.instant().minus(TOMBSTONE_RETENTION));
        if (purged > 0) {
            log.info("Purged {} search tombstones", purged);
        }
    }
}
