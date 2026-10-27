package com.marketwave.listing.domain.moderation;

import java.util.List;
import java.util.Optional;

/**
 * Chain of Responsibility. Each check inspects the ad, records a finding if it has one, and
 * passes the ad on; a blocking finding ends the chain early (no need to keep reviewing an
 * ad that is already rejected). New rules, like an AI scam detector, are added as one more
 * link without touching the others.
 */
public abstract class ModerationCheck {

    private ModerationCheck next;

    /** Appends {@code next} after this link and returns it, so chains read left to right. */
    public ModerationCheck then(ModerationCheck next) {
        this.next = next;
        return next;
    }

    public final void handle(ModerationSubject subject, List<Finding> findings) {
        inspect(subject).ifPresent(findings::add);
        boolean blocked = findings.stream().anyMatch(finding -> finding.severity() == Finding.Severity.BLOCK);
        if (next != null && !blocked) {
            next.handle(subject, findings);
        }
    }

    protected abstract Optional<Finding> inspect(ModerationSubject subject);
}
