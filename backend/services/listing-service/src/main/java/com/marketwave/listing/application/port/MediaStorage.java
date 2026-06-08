package com.marketwave.listing.application.port;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * Object storage for photos. Strategy interface: S3-compatible storage in every real
 * environment, an in-memory implementation in tests.
 */
public interface MediaStorage {

    /** A URL the browser PUTs the file to directly, so the bytes never pass through this service. */
    record PresignedUpload(String url, Map<String, String> requiredHeaders, Instant expiresAt) {
    }

    record StoredObject(long sizeBytes, String contentType) {
    }

    PresignedUpload presignUpload(String key, String contentType, long sizeBytes, Duration validFor);

    Optional<StoredObject> stat(String key);

    byte[] read(String key);

    void write(String key, byte[] content, String contentType);

    void delete(Collection<String> keys);
}
