package com.marketwave.commons.web.env;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Profiles;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * With the {@code prod} profile a service won't start while a secret still has its development
 * value: the repository, compose and .env.example publish those, so they protect nothing. Nor
 * with the mock payment gateway, or the refresh cookie allowed over plain HTTP. Runs last, after
 * every config source is in.
 */
public class ProductionSecretsCheck implements EnvironmentPostProcessor, Ordered {

    /** Settings that hold secrets in one service or another. */
    static final List<String> SECRETS = List.of(
            "spring.datasource.password",
            "spring.data.redis.password",
            "spring.mail.password",
            "marketwave.media.access-key",
            "marketwave.media.secret-key",
            "marketwave.identity.keys.encryption-secret",
            "marketwave.identity.bootstrap-admin.password",
            "marketwave.commerce.payhere.merchant-secret",
            "marketwave.site.revalidate-secret");

    /** The development values: the per-service "*_secret" passwords, mw_*, "dev-*", "change-me", the demo admin's. */
    static final Pattern DEVELOPMENT = Pattern.compile(
            "^(\\w+_secret|mw_\\w+|dev-.*|.*change-?me.*|MarketWave-2026-dev)$", Pattern.CASE_INSENSITIVE);

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        List<String> problems = problems(environment);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Refusing to start in production: " + String.join("; ", problems)
                                            + ". Set them from the deployment's secrets (docs/runbook.md).");
        }
    }

    static List<String> problems(ConfigurableEnvironment environment) {
        List<String> problems = new ArrayList<>();
        if (!environment.acceptsProfiles(Profiles.of("prod"))) {
            return problems;
        }
        for (String key : SECRETS) {
            String value = environment.getProperty(key);
            if (value != null && DEVELOPMENT.matcher(value.strip()).matches()) {
                problems.add(key + " has its development value");
            }
        }
        if ("MOCK".equalsIgnoreCase(environment.getProperty("marketwave.commerce.gateway"))) {
            problems.add("marketwave.commerce.gateway is MOCK (slots would be granted without payment)");
        }
        if ("false".equalsIgnoreCase(environment.getProperty("marketwave.identity.refresh-cookie.secure"))) {
            problems.add("marketwave.identity.refresh-cookie.secure is false (the session cookie would travel over plain HTTP)");
        }
        return problems;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
