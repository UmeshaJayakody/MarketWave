package com.marketwave.commons.jpa;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.DefaultPropertiesPropertySource;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.Map;

/**
 * Persistence settings every service needs regardless of environment, shipped with the
 * library as lowest-precedence defaults (any application.yml, config-repo file or env var
 * still wins). Services therefore behave the same when started without the config server,
 * e.g. in tests.
 */
public class PersistenceDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        DefaultPropertiesPropertySource.addOrMerge(Map.of(
                // Every service shares one Postgres: eight connections at most (eleven services stay
                // under its limit with room for a second replica of some), two kept open when quiet.
                // Calls are short, on virtual threads; DB_POOL_SIZE raises one service's share.
                "spring.datasource.hikari.maximum-pool-size", "${DB_POOL_SIZE:8}",
                "spring.datasource.hikari.minimum-idle", "2",
                "spring.datasource.hikari.idle-timeout", "300000",
                // Schema changes only through Flyway; Hibernate just checks entities match.
                "spring.jpa.hibernate.ddl-auto", "validate",
                // No lazy loading outside the service layer's transaction.
                "spring.jpa.open-in-view", "false",
                "spring.jpa.properties.hibernate.jdbc.time_zone", "UTC",
                // db/commons: outbox, inbox and shedlock tables from commons-events.
                "spring.flyway.locations", "classpath:db/migration,classpath:db/commons"
        ), environment.getPropertySources());
    }
}
