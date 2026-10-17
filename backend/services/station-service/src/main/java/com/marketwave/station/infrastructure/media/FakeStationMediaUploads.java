package com.marketwave.station.infrastructure.media;

import com.marketwave.station.application.port.StationMediaUploads;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

/** For tests and runs without object storage: hands out URLs that nothing serves. */
public class FakeStationMediaUploads implements StationMediaUploads {

    private final String publicBaseUrl;
    private final Clock clock;

    public FakeStationMediaUploads(String publicBaseUrl, Clock clock) {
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
