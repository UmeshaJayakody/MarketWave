package com.marketwave.commons.security;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.DefaultPropertiesPropertySource;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.Map;

/**
 * Where to fetch identity-service's public keys and which audience tokens must carry, as
 * lowest-precedence defaults: a service started without the config server still verifies
 * tokens. {@code IDENTITY_JWKS_URI} points it elsewhere (e.g. the compose network).
 */
public class SecurityDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        DefaultPropertiesPropertySource.addOrMerge(Map.of(
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                "${IDENTITY_JWKS_URI:http://localhost:8081/.well-known/jwks.json}",
                "spring.security.oauth2.resourceserver.jwt.audiences", "marketwave-api"
        ), environment.getPropertySources());
    }
}
