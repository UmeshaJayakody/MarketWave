package com.marketwave.site.infrastructure;

import com.marketwave.commons.events.Topics;
import com.marketwave.site.application.port.StoreMediaUploads;
import com.marketwave.site.infrastructure.media.FakeStoreMediaUploads;
import com.marketwave.site.infrastructure.media.MediaProperties;
import com.marketwave.site.infrastructure.media.S3StoreMediaUploads;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MediaProperties.class)
public class SiteInfrastructureConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    NewTopic siteEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                             @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.SITE_EVENTS).partitions(partitions).replicas(replicas).build();
    }

    /** Strategy chosen by configuration: real presigned S3 uploads, or fake URLs in tests. */
    @Bean
    StoreMediaUploads storeMediaUploads(MediaProperties properties, Clock clock) {
        return "memory".equals(properties.storage())
                ? new FakeStoreMediaUploads(properties.publicBaseUrl(), clock)
                : new S3StoreMediaUploads(properties);
    }
}
