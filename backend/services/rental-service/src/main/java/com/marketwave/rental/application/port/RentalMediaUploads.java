package com.marketwave.rental.application.port;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/** Lets the browser upload a rental photo straight to object storage. */
public interface RentalMediaUploads {

    Presigned presign(String key, String contentType, Duration validFor);

    /** Where browsers will load the object from once uploaded. */
    String publicUrl(String key);

    record Presigned(String url, Map<String, String> headers, Instant expiresAt) {
    }
}
