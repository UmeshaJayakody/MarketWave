package com.marketwave.rental.infrastructure;

import com.marketwave.commons.events.Topics;
import com.marketwave.rental.application.port.RentalMediaUploads;
import com.marketwave.rental.infrastructure.media.FakeRentalMediaUploads;
import com.marketwave.rental.infrastructure.media.MediaProperties;
import com.marketwave.rental.infrastructure.media.S3RentalMediaUploads;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MediaProperties.class)
public class RentalInfrastructureConfiguration {

    /** Injected everywhere time matters, so tests can pin "now". */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Partitions keyed by vehicle keep each vehicle's events in order. */
    @Bean
    NewTopic rentalEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                                @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.RENTAL_EVENTS).partitions(partitions).replicas(replicas).build();
    }

    /** Strategy chosen by configuration: real presigned S3 uploads, or fake URLs in tests. */
    @Bean
    RentalMediaUploads rentalMediaUploads(MediaProperties properties, Clock clock) {
        return "memory".equals(properties.storage())
                ? new FakeRentalMediaUploads(properties.publicBaseUrl(), clock)
                : new S3RentalMediaUploads(properties);
    }
}
