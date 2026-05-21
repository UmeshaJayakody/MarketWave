package com.marketwave.configserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Centralized configuration. Every service imports {@code configserver:} at startup and
 * receives {@code application.yml} + {@code <service>.yml} + profile overrides from
 * config-repo. Changing a value and calling {@code POST /actuator/busrefresh} here pushes a
 * refresh event over Kafka (Spring Cloud Bus), and every instance re-binds its
 * {@code @RefreshScope} beans without a restart.
 */
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
