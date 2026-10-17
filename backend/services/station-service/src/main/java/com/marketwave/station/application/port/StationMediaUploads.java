package com.marketwave.station.application.port;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/** Lets the browser upload a station photo straight to object storage. */
public interface StationMediaUploads {

    Presigned presign(String key, String contentType, Duration validFor);

    /** Where browsers will load the object from once uploaded. */
    String publicUrl(String key);

    record Presigned(String url, Map<String, String> headers, Instant expiresAt) {
    }
}
