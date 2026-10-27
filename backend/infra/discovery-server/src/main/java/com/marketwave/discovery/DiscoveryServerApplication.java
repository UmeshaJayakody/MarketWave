package com.marketwave.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * Service registry. Instances register on startup and send heartbeats; callers resolve
 * {@code lb://listing-service} to a live instance with Spring Cloud LoadBalancer
 * (client-side load balancing, round robin by default). On Kubernetes, cluster DNS +
 * Services can replace this; see docs/adr/0006-service-discovery.md.
 */
@SpringBootApplication
@EnableEurekaServer
public class DiscoveryServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiscoveryServerApplication.class, args);
    }
}
