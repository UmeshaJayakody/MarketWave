package com.marketwave.site.domain.document;

/** One problem in a site document, e.g. {@code pages[0].blocks[2].props.heading: is required}. */
public record Violation(String path, String message) {

    @Override
    public String toString() {
        return path + ": " + message;
    }
}
