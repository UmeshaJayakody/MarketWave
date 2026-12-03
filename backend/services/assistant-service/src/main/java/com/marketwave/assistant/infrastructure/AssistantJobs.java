package com.marketwave.assistant.infrastructure;

import com.marketwave.assistant.application.AssistantService;
import com.marketwave.assistant.application.KnowledgeService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Keeping the library and the chats in order. At start: the help shipped with this version,
 * and the guides as site-service has them (in case events were missed; tried again every few
 * minutes until site-service answers, since services start together). Then: vectors for new
 * pieces, a daily check of the guides, and old chats removed. One replica at a time (ShedLock).
 */
@Component
public class AssistantJobs {

    private static final Logger log = LoggerFactory.getLogger(AssistantJobs.class);

    private final KnowledgeService knowledge;
    private final AssistantService assistant;
    private final boolean jobsEnabled;
    private final AtomicBoolean guidesChecked = new AtomicBoolean();

    public AssistantJobs(KnowledgeService knowledge, AssistantService assistant,
                         @Value("${marketwave.assistant.jobs-enabled:true}") boolean jobsEnabled) {
        this.knowledge = knowledge;
        this.assistant = assistant;
        this.jobsEnabled = jobsEnabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void atStart() {
        if (!jobsEnabled) {
            return;
        }
        knowledge.syncHelp();
        guidesChecked.set(knowledge.reconcileGuides());
    }

    @Scheduled(fixedDelay = 2, initialDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void checkGuidesUntilDone() {
        if (jobsEnabled && !guidesChecked.get()) {
            guidesChecked.set(knowledge.reconcileGuides());
        }
    }

    @Scheduled(fixedDelayString = "${marketwave.assistant.embed-interval:PT30S}", initialDelayString = "PT20S")
    @SchedulerLock(name = "embed-assistant-knowledge", lockAtMostFor = "PT10M")
    public void embedPending() {
        if (!jobsEnabled) {
            return;
        }
        int embedded = knowledge.embedPending(16);
        if (embedded > 0) {
            log.info("Embedded {} pieces of help and guides", embedded);
        }
    }

    @Scheduled(cron = "${marketwave.assistant.reconcile-cron:0 15 4 * * *}")
    @SchedulerLock(name = "reconcile-assistant-guides", lockAtMostFor = "PT10M")
    public void reconcileGuides() {
        if (jobsEnabled) {
            guidesChecked.set(knowledge.reconcileGuides());
        }
    }

    @Scheduled(cron = "${marketwave.assistant.purge-cron:0 45 3 * * *}")
    @SchedulerLock(name = "purge-assistant-chats", lockAtMostFor = "PT10M")
    public void purgeExpired() {
        if (!jobsEnabled) {
            return;
        }
        int removed = assistant.purgeExpired();
        if (removed > 0) {
            log.info("Removed {} expired assistant chats", removed);
        }
    }
}
