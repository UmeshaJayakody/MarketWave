package com.marketwave.identity.infrastructure;

import com.marketwave.commons.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class IdentityInfrastructureConfiguration {

    /** Injected everywhere time matters, so tests can pin "now". */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** The topic this service publishes to; partitions keyed by user ID keep each user's events in order. */
    @Bean
    NewTopic identityEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                                 @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.IDENTITY_EVENTS).partitions(partitions).replicas(replicas).build();
    }
}
