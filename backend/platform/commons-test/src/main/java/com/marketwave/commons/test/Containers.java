package com.marketwave.commons.test;

import com.redis.testcontainers.RedisContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Container definitions shared by every service's integration tests. Images match
 * deploy/compose so tests run against the same database and broker versions as the app.
 * <p>
 * Services that need PostGIS/pgvector (search-service) set the system property
 * {@code marketwave.test.postgres-image} to the image built from deploy/postgres.
 */
public final class Containers {

    public static final String DEFAULT_POSTGRES_IMAGE = "postgres:16-alpine";
    public static final String KAFKA_IMAGE = "apache/kafka-native:4.1.2";
    public static final String REDIS_IMAGE = "redis:7.4-alpine";

    private Containers() {
    }

    public static PostgreSQLContainer postgres() {
        String image = System.getProperty("marketwave.test.postgres-image", DEFAULT_POSTGRES_IMAGE);
        return new PostgreSQLContainer(DockerImageName.parse(image).asCompatibleSubstituteFor("postgres"))
                .withDatabaseName("marketwave_test");
    }

    public static KafkaContainer kafka() {
        return new KafkaContainer(DockerImageName.parse(KAFKA_IMAGE));
    }

    public static RedisContainer redis() {
        return new RedisContainer(DockerImageName.parse(REDIS_IMAGE));
    }
}
