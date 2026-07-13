package com.marketwave.listing.infrastructure.jobs;

import com.marketwave.listing.application.EngagementService;
import com.marketwave.listing.application.ListingMaintenance;
import com.marketwave.listing.application.PhotoProcessor;
import com.marketwave.listing.application.SlotCoordinator;
import com.marketwave.listing.domain.AdMediaRepository;
import com.marketwave.listing.domain.MediaStatus;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/**
 * Scheduled work. Each replica schedules every job; ShedLock lets exactly one run each
 * occurrence (leader-follower), so ads are not expired twice or views flushed twice.
 */
@Component
public class ListingJobs {

    private final ListingMaintenance maintenance;
    private final EngagementService engagement;
    private final PhotoProcessor photoProcessor;
    private final AdMediaRepository photos;
    private final SlotCoordinator slots;
    private final Clock clock;

    public ListingJobs(ListingMaintenance maintenance, EngagementService engagement, PhotoProcessor photoProcessor,
                       AdMediaRepository photos, SlotCoordinator slots, Clock clock) {
        this.maintenance = maintenance;
        this.engagement = engagement;
        this.photoProcessor = photoProcessor;
        this.photos = photos;
        this.slots = slots;
        this.clock = clock;
    }

    @Scheduled(cron = "${marketwave.listing.expiry-cron:0 15 * * * *}")
    @SchedulerLock(name = "expire-ads", lockAtMostFor = "PT10M")
    public void expireAds() {
        maintenance.expireDueAds();
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT30S")
    @SchedulerLock(name = "flush-ad-views", lockAtMostFor = "PT50S")
    public void flushViews() {
        engagement.flushViews();
    }

    @Scheduled(fixedDelayString = "PT2M", initialDelayString = "PT1M")
    @SchedulerLock(name = "retry-stuck-photos", lockAtMostFor = "PT5M")
    public void retryStuckPhotos() {
        photos.findByStatusAndUpdatedAtBefore(MediaStatus.PROCESSING, clock.instant().minus(Duration.ofMinutes(2)))
                .forEach(photo -> photoProcessor.process(photo.getId()));
    }

    /** The slot saga's timeout and retry: ads waiting too long for commerce-service ask again. */
    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT1M")
    @SchedulerLock(name = "resend-slot-requests", lockAtMostFor = "PT5M")
    public void resendSlotRequests() {
        slots.resendWaitingRequests();
    }
}
