package com.marketwave.commerce.infrastructure.scheduling;

import com.marketwave.commerce.application.AuctionService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background jobs. Every instance schedules them; ShedLock lets one run at a time
 * (leader-follower), so an auction is never closed, and announced, twice.
 */
@Component
@ConditionalOnProperty(name = "marketwave.commerce.jobs-enabled", havingValue = "true", matchIfMissing = true)
public class CommerceJobs {

    private final AuctionService auctions;

    public CommerceJobs(AuctionService auctions) {
        this.auctions = auctions;
    }

    @Scheduled(fixedDelay = 10_000, initialDelay = 15_000)
    @SchedulerLock(name = "commerce.close-auctions", lockAtMostFor = "PT2M")
    void closeEndedAuctions() {
        auctions.closeDue();
    }
}
