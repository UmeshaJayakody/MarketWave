package com.marketwave.listing.infrastructure.storage;

import com.marketwave.listing.application.MediaProperties;
import com.marketwave.listing.application.port.MediaStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CORSRule;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

import java.net.URI;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Any S3-compatible store (RustFS locally; AWS S3, Cloudflare R2 or OCI Object Storage in
 * production) through the AWS SDK with path-style addressing.
 */
public class S3MediaStorage implements MediaStorage, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(S3MediaStorage.class);
    /** Variants are content-addressed by photo ID and never change, so browsers may cache them forever. */
    private static final String IMMUTABLE = "public, max-age=31536000, immutable";

    private final S3Client s3;
    private final S3Presigner presigner;
    private final String bucket;

    public S3MediaStorage(MediaProperties properties) {
        var credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(properties.accessKey(), properties.secretKey()));
        var pathStyle = S3Configuration.builder().pathStyleAccessEnabled(true).build();
        this.bucket = properties.bucket();
        this.s3 = S3Client.builder()
                .endpointOverride(URI.create(properties.endpoint()))
                .region(Region.of(properties.region()))
                .credentialsProvider(credentials)
                .serviceConfiguration(pathStyle)
                .build();
        this.presigner = S3Presigner.builder()
                .endpointOverride(URI.create(properties.endpoint()))
                .region(Region.of(properties.region()))
                .credentialsProvider(credentials)
                .serviceConfiguration(pathStyle)
                .build();
    }

    @Override
    public PresignedUpload presignUpload(String key, String contentType, long sizeBytes, Duration validFor) {
        PresignedPutObjectRequest presigned = presigner.presignPutObject(request -> request
                .signatureDuration(validFor)
                .putObjectRequest(PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build()));
        return new PresignedUpload(presigned.url().toString(), Map.of("Content-Type", contentType), presigned.expiration());
    }

    @Override
    public Optional<StoredObject> stat(String key) {
        try {
            HeadObjectResponse head = s3.headObject(request -> request.bucket(bucket).key(key));
            return Optional.of(new StoredObject(head.contentLength(), head.contentType()));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public byte[] read(String key) {
        return s3.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asByteArray();
    }

    @Override
    public void write(String key, byte[] content, String contentType) {
        s3.putObject(request -> request.bucket(bucket).key(key).contentType(contentType).cacheControl(IMMUTABLE),
                RequestBody.fromBytes(content));
    }

    @Override
    public void delete(Collection<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        List<ObjectIdentifier> objects = keys.stream().map(key -> ObjectIdentifier.builder().key(key).build()).toList();
        s3.deleteObjects(request -> request.bucket(bucket).delete(Delete.builder().objects(objects).quiet(true).build()));
    }

    /**
     * Development convenience: creates the bucket, lets anyone read photos (they are public
     * on the site anyway), and allows browser uploads from the frontend origins. In
     * production the bucket is provisioned by infrastructure, usually behind a CDN.
     */
    public void prepareBucket(List<String> allowedOrigins) {
        try {
            try {
                s3.headBucket(request -> request.bucket(bucket));
            } catch (NoSuchBucketException e) {
                s3.createBucket(request -> request.bucket(bucket));
                log.info("Created media bucket {}", bucket);
            }
            s3.putBucketPolicy(request -> request.bucket(bucket).policy("""
                    {"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":"*",\
                    "Action":["s3:GetObject"],"Resource":["arn:aws:s3:::%s/*"]}]}""".formatted(bucket)));
            s3.putBucketCors(request -> request.bucket(bucket).corsConfiguration(cors -> cors.corsRules(CORSRule.builder()
                    .allowedOrigins(allowedOrigins)
                    .allowedMethods("PUT", "GET", "HEAD")
                    .allowedHeaders("*")
                    .exposeHeaders("ETag")
                    .maxAgeSeconds(3600)
                    .build())));
        } catch (S3Exception e) {
            log.warn("Could not prepare media bucket {}: {}", bucket, e.awsErrorDetails().errorMessage());
        } catch (RuntimeException e) {
            log.warn("Object storage unreachable while preparing bucket {}: {}", bucket, e.getMessage());
        }
    }

    @Override
    public void close() {
        presigner.close();
        s3.close();
    }
}
