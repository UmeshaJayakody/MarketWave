package com.marketwave.notification.infrastructure.scheduling;

import com.marketwave.notification.application.EmailDispatcher;
import com.marketwave.notification.application.InboxService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background jobs. Every instance schedules them, but ShedLock (a row in the shedlock table)
 * lets only one run at a time: two instances sending the same queue would email people twice.
 */
@Component
@ConditionalOnProperty(name = "marketwave.notification.jobs-enabled", havingValue = "true", matchIfMissing = true)
public class NotificationJobs {

    private final EmailDispatcher emails;
    private final InboxService inbox;

    public NotificationJobs(EmailDispatcher emails, InboxService inbox) {
        this.emails = emails;
        this.inbox = inbox;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 10_000)
    @SchedulerLock(name = "notification.send-emails", lockAtMostFor = "PT5M")
    void sendEmails() {
        emails.sendDue();
    }

    @Scheduled(cron = "0 30 3 * * *")
    @SchedulerLock(name = "notification.purge-old", lockAtMostFor = "PT30M")
    void purgeOldNotifications() {
        inbox.purgeOld();
    }
}
