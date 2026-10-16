package com.marketwave.notification.application;

import com.marketwave.commons.mail.MailBrand;
import com.marketwave.notification.application.port.DealerSites;
import com.marketwave.notification.application.port.EmailSender;
import com.marketwave.notification.application.port.EmailSender.OutgoingEmail;
import com.marketwave.notification.domain.QueuedEmail;
import com.marketwave.notification.domain.QueuedEmailRepository;
import com.marketwave.notification.domain.Recipient;
import com.marketwave.notification.domain.RecipientRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Sends queued email. Runs on one instance at a time (the schedule is leader-elected with
 * ShedLock), and never holds a database transaction while talking to the mail server: rows
 * are read, the email is sent, then the outcome is recorded in a short transaction of its own.
 * A crash between sending and recording means the email may go out twice (at least once),
 * never that it is lost.
 */
@Service
public class EmailDispatcher {

    public record Result(int sent, int skipped, int failed) {

        Result plus(Outcome outcome) {
            return switch (outcome) {
                case SENT -> new Result(sent + 1, skipped, failed);
                case SKIPPED -> new Result(sent, skipped + 1, failed);
                case FAILED -> new Result(sent, skipped, failed + 1);
            };
        }
    }

    enum Outcome { SENT, SKIPPED, FAILED }

    private static final Logger log = LoggerFactory.getLogger(EmailDispatcher.class);
    private static final int BATCH = 50;

    private final QueuedEmailRepository queue;
    private final RecipientRepository recipients;
    private final EmailSender sender;
    private final NotificationProperties properties;
    private final DealerSites sites;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final TransactionTemplate readOnly;

    public EmailDispatcher(QueuedEmailRepository queue, RecipientRepository recipients, EmailSender sender,
                           NotificationProperties properties, DealerSites sites, Clock clock,
                           PlatformTransactionManager transactionManager) {
        this.queue = queue;
        this.recipients = recipients;
        this.sender = sender;
        this.properties = properties;
        this.sites = sites;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
    }

    public Result sendDue() {
        Instant now = clock.instant();
        Result result = new Result(0, 0, 0);
        for (QueuedEmail email : readOnly.execute(status -> queue.findDueImmediate(now, Limit.of(BATCH)))) {
            result = result.plus(send(List.of(email)));
        }
        for (UUID userId : readOnly.execute(status -> queue.findUsersWithDueDigest(now, Limit.of(BATCH)))) {
            result = result.plus(send(readOnly.execute(status -> queue.findPendingDigest(userId))));
        }
        if (result.sent() + result.skipped() + result.failed() > 0) {
            log.info("Email run: {} sent, {} skipped, {} failed", result.sent(), result.skipped(), result.failed());
        }
        return result;
    }

    private Outcome send(List<QueuedEmail> emails) {
        if (emails.isEmpty()) {
            return Outcome.SKIPPED;
        }
        Optional<Recipient> recipient = readOnly.execute(status -> recipients.findById(emails.getFirst().getUserId()));
        if (recipient.isEmpty()) {
            // Their account event may not have arrived yet: try again later.
            record(emails, email -> email.failed("Recipient not known yet", clock.instant()));
            return Outcome.FAILED;
        }
        if (!recipient.get().canBeEmailed()) {
            record(emails, email -> email.skipped("Email not confirmed, or account suspended", clock.instant()));
            return Outcome.SKIPPED;
        }
        try {
            sender.send(render(recipient.get(), emails));
            record(emails, email -> email.sent(clock.instant()));
            return Outcome.SENT;
        } catch (RuntimeException e) {
            log.warn("Could not send email to user {}: {}", recipient.get().getUserId(), e.getMessage());
            record(emails, email -> email.failed(e.getMessage(), clock.instant()));
            return Outcome.FAILED;
        }
    }

    /** A dealer website's customer gets the email in the dealer's name, with links to the dealer's site. */
    private OutgoingEmail render(Recipient recipient, List<QueuedEmail> emails) {
        String base = recipient.isCustomer() ? sites.urlOf(recipient.getSiteHandle()) : properties.frontendUrl();
        MailBrand brand = recipient.isCustomer() ? brandOf(recipient.getSiteHandle()) : MailBrand.marketWave(properties.frontendUrl());
        String settings = base + (recipient.isCustomer() ? "/account/settings" : "/account/notifications");
        QueuedEmail first = emails.getFirst();
        if (first.getDelivery() == QueuedEmail.Delivery.IMMEDIATE) {
            return new OutgoingEmail(recipient.getEmail(), recipient.getDisplayName(), first.getSubject(), first.getHeadline(),
                    first.getBody(), List.of(), first.getActionText(), url(base, first.getLink()), settings, brand,
                    first.getCategory(), first.getImageUrl());
        }
        List<OutgoingEmail.Item> items = emails.stream()
                .map(email -> new OutgoingEmail.Item(email.getHeadline(), email.getBody(), url(base, email.getLink())))
                .toList();
        String subject = items.size() == 1 ? first.getHeadline() : items.size() + " new vehicles match your saved searches";
        return new OutgoingEmail(recipient.getEmail(), recipient.getDisplayName(), subject,
                "New matches for your saved searches", null, items, "See your saved searches",
                base + "/account/searches", settings, brand, first.getCategory(), null);
    }

    private MailBrand brandOf(String site) {
        String url = sites.urlOf(site);
        try {
            return sites.find(site)
                    .map(found -> MailBrand.dealer(found.name(), found.logoUrl(), found.primary(), url, found.signOff(),
                            found.email()))
                    .orElseGet(() -> MailBrand.dealer(site, null, null, url, null, null));
        } catch (RuntimeException e) {
            log.warn("Could not read dealer site {} for an email; sending it unbranded: {}", site, e.getMessage());
            return MailBrand.dealer(site, null, null, url, null, null);
        }
    }

    private static String url(String base, String link) {
        return link == null ? base : base + link;
    }

    private void record(List<QueuedEmail> emails, Consumer<QueuedEmail> outcome) {
        List<UUID> ids = emails.stream().map(QueuedEmail::getId).toList();
        tx.executeWithoutResult(status -> queue.findAllById(ids).forEach(outcome));
    }
}
