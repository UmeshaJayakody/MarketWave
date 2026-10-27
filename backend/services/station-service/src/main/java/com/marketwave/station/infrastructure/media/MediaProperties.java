package com.marketwave.station.infrastructure.media;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Object storage for station photos; {@code storage: memory} skips S3 (tests). */
@ConfigurationProperties("marketwave.media")
public record MediaProperties(String storage, String bucket, String endpoint, String region, String accessKey,
                              String secretKey, String publicBaseUrl) {
}
