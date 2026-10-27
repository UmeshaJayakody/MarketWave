package com.marketwave.listing.domain.moderation;

import java.util.List;
import java.util.stream.Collectors;

/** Result of running the moderation chain over an ad. */
public record ModerationReport(List<Finding> findings) {

    public ModerationReport {
        findings = List.copyOf(findings);
    }

    public static ModerationReport clean() {
        return new ModerationReport(List.of());
    }

    public boolean blocked() {
        return findings.stream().anyMatch(finding -> finding.severity() == Finding.Severity.BLOCK);
    }

    public boolean isClean() {
        return findings.isEmpty();
    }

    public List<String> findingCodes() {
        return findings.stream().map(Finding::code).toList();
    }

    /** Human-readable reasons, e.g. for a rejection message shown to the seller. */
    public String summary() {
        return findings.stream().map(Finding::message).collect(Collectors.joining(" "));
    }
}
