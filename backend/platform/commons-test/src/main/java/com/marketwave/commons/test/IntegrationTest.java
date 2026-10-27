package com.marketwave.commons.test;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Full-context test against real infrastructure (Testcontainers). Tagged {@code integration}
 * so the default build skips it; run with {@code mvn verify -Pit} when Docker is up.
 * Combine with {@code @Import(PostgresTestConfiguration.class)} etc.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Tag("integration")
@SpringBootTest
@ActiveProfiles("test")
public @interface IntegrationTest {
}
