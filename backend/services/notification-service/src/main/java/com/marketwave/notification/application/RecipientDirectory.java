package com.marketwave.notification.application;

import com.marketwave.notification.domain.Recipient;
import com.marketwave.notification.domain.RecipientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;
import java.util.function.Consumer;

/** Who can be emailed, kept in step with identity events (event-carried state). */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class RecipientDirectory {

    private final RecipientRepository recipients;
    private final Clock clock;

    public RecipientDirectory(RecipientRepository recipients, Clock clock) {
        this.recipients = recipients;
        this.clock = clock;
    }

    public void registered(UUID userId, String email, String displayName, boolean emailVerified, UUID siteId,
                           String siteHandle) {
        update(userId, recipient -> recipient.registered(email, displayName, emailVerified, siteId, siteHandle,
                clock.instant()));
    }

    public void emailVerified(UUID userId, String email) {
        update(userId, recipient -> recipient.emailVerified(email, clock.instant()));
    }

    public void renamed(UUID userId, String displayName) {
        update(userId, recipient -> recipient.renamed(displayName, clock.instant()));
    }

    public void suspended(UUID userId, boolean suspended) {
        update(userId, recipient -> recipient.suspended(suspended, clock.instant()));
    }

    private void update(UUID userId, Consumer<Recipient> change) {
        Recipient recipient = recipients.findById(userId).orElseGet(() -> new Recipient(userId, clock.instant()));
        change.accept(recipient);
        recipients.save(recipient);
    }
}
