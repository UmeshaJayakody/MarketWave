package com.marketwave.commons.web.env;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.DefaultPropertiesPropertySource;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.Map;

/** Web defaults shared by all servlet services, at lowest precedence so any config can override them. */
public class WebDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        DefaultPropertiesPropertySource.addOrMerge(Map.of(
                // Each request on a Java 21 virtual thread: blocking I/O without exhausting a thread pool.
                "spring.threads.virtual.enabled", "true",
                // Trust X-Forwarded-* from the gateway when building absolute URLs.
                "server.forward-headers-strategy", "framework",
                "server.shutdown", "graceful",
                "server.error.include-stacktrace", "never",
                "server.error.include-message", "never",
                // Jackson 3 rejects null/missing values for primitive fields by default; an omitted
                // optional flag (e.g. "seller") should simply mean false.
                "spring.jackson.deserialization.fail-on-null-for-primitives", "false"
        ), environment.getPropertySources());
    }
}
