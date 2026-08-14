package com.marketwave.listing.domain.moderation;

import java.util.ArrayList;
import java.util.List;

/** Runs the configured chain of checks and collects the findings. */
public class ModerationPipeline {

    private final ModerationCheck first;

    public ModerationPipeline(List<ModerationCheck> checks) {
        if (checks.isEmpty()) {
            throw new IllegalArgumentException("At least one moderation check is required");
        }
        this.first = checks.getFirst();
        ModerationCheck link = first;
        for (ModerationCheck check : checks.subList(1, checks.size())) {
            link = link.then(check);
        }
    }

    /** The default chain, cheapest and most decisive checks first. */
    public static ModerationPipeline standard() {
        return new ModerationPipeline(List.of(
                new Checks.ProhibitedContent(),
                new Checks.ContactDetailsInText(),
                new Checks.ImplausiblePrice(),
                new Checks.AiScamSignal(),
                new Checks.DuplicateListing(),
                new Checks.FirstListingBySeller()));
    }

    public ModerationReport evaluate(ModerationSubject subject) {
        List<Finding> findings = new ArrayList<>();
        first.handle(subject, findings);
        return new ModerationReport(findings);
    }
}
