package com.marketwave.listing.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** {@code marketwave.media.*}: where photos live and how browsers reach them. */
@ConfigurationProperties("marketwave.media")
public record MediaProperties(String storage, String bucket, String endpoint, String region, String accessKey,
                              String secretKey, String publicBaseUrl, boolean createBucket, Duration uploadUrlTtl) {

    public MediaProperties {
        uploadUrlTtl = uploadUrlTtl == null ? Duration.ofMinutes(10) : uploadUrlTtl;
    }

    public String publicUrl(String key) {
        return key == null ? null : publicBaseUrl.replaceAll("/+$", "") + "/" + key;
    }
}
