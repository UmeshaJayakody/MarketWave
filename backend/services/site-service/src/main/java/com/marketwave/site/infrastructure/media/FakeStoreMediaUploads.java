package com.marketwave.site.infrastructure.media;

import com.marketwave.site.application.port.StoreMediaUploads;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

/** For tests and runs without object storage: hands out URLs that nothing serves. */
public class FakeStoreMediaUploads implements StoreMediaUploads {

    private final String publicBaseUrl;
    private final Clock clock;

    public FakeStoreMediaUploads(String publicBaseUrl, Clock clock) {
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
        this.clock = clock;
    }

    @Override
    public Presigned presign(String key, String contentType, Duration validFor) {
        return new Presigned(publicBaseUrl + "/" + key + "?upload", Map.of("Content-Type", contentType),
                clock.instant().plus(validFor));
    }

    @Override
    public String publicUrl(String key) {
        return publicBaseUrl + "/" + key;
    }
}
