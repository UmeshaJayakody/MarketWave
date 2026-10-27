package com.marketwave.search.infrastructure;

import com.marketwave.commons.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class SearchInfrastructureConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Saved-search alerts, keyed by saved search ID. */
    @Bean
    NewTopic searchEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                               @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.SEARCH_EVENTS).partitions(partitions).replicas(replicas).build();
    }
}
