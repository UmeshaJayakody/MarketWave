package com.marketwave.station.infrastructure.media;

import com.marketwave.station.application.port.StationMediaUploads;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

/**
 * Presigned uploads into the shared media bucket (under stations/). The bucket, its public-read
 * policy and CORS are prepared by listing-service, which owns the media bucket locally.
 */
public class S3StationMediaUploads implements StationMediaUploads, AutoCloseable {

    private static final String CACHE_FOREVER = "public, max-age=31536000, immutable";

    private final S3Presigner presigner;
    private final String bucket;
    private final String publicBaseUrl;

    public S3StationMediaUploads(MediaProperties properties) {
        this.bucket = properties.bucket();
        this.publicBaseUrl = properties.publicBaseUrl().replaceAll("/+$", "");
        this.presigner = S3Presigner.builder()
                .endpointOverride(URI.create(properties.endpoint()))
                .region(Region.of(properties.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Override
    public Presigned presign(String key, String contentType, Duration validFor) {
        PresignedPutObjectRequest presigned = presigner.presignPutObject(request -> request
                .signatureDuration(validFor)
                .putObjectRequest(PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType)
                        .cacheControl(CACHE_FOREVER).build()));
        return new Presigned(presigned.url().toString(),
                Map.of("Content-Type", contentType, "Cache-Control", CACHE_FOREVER), presigned.expiration());
    }

    @Override
    public String publicUrl(String key) {
        return publicBaseUrl + "/" + key;
    }

    @Override
    public void close() {
        presigner.close();
    }
}
