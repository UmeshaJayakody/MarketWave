package com.marketwave.search.infrastructure;

import com.marketwave.commons.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration(proxyBeanMethods = false)
public class SearchInfrastructureConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Where comparisons are written: a virtual thread each, so a slow model holds no request
     * thread. How many reach the model at once is the AI guard's bulkhead.
     */
    @Bean(destroyMethod = "close")
    ExecutorService comparisonExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /** Saved-search alerts, keyed by saved search ID. */
    @Bean
    NewTopic searchEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                               @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.SEARCH_EVENTS).partitions(partitions).replicas(replicas).build();
    }
}
