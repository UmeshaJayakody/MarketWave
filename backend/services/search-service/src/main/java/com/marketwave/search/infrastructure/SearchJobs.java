package com.marketwave.search.infrastructure;

import com.marketwave.search.application.port.AdDocumentStore;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private final Clock clock;

    public SearchJobs(AdDocumentStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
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
