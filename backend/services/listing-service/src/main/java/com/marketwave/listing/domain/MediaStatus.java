package com.marketwave.listing.domain;

public enum MediaStatus {
    /** Upload URL issued, file not confirmed yet. */
    PENDING_UPLOAD,
    /** File stored; thumbnails being generated. */
    PROCESSING,
    READY,
    FAILED
}
