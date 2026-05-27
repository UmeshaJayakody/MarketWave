package com.marketwave.identity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Accounts and sessions. The only service that can mint access tokens: it signs them with
 * RSA keys and publishes the public halves at {@code /.well-known/jwks.json}, which every
 * other service uses to verify tokens locally.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableAsync
public class IdentityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IdentityServiceApplication.class, args);
    }
}
