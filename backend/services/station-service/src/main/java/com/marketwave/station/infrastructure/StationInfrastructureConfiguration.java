package com.marketwave.station.infrastructure;

import com.marketwave.commons.events.Topics;
import com.marketwave.station.application.port.StationMediaUploads;
import com.marketwave.station.infrastructure.media.FakeStationMediaUploads;
import com.marketwave.station.infrastructure.media.MediaProperties;
import com.marketwave.station.infrastructure.media.S3StationMediaUploads;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MediaProperties.class)
public class StationInfrastructureConfiguration {

    /** Injected everywhere time matters, so tests can pin "now". */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Partitions keyed by station keep each station's events in order. */
    @Bean
    NewTopic stationEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                                @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.STATION_EVENTS).partitions(partitions).replicas(replicas).build();
    }

    /** Strategy chosen by configuration: real presigned S3 uploads, or fake URLs in tests. */
    @Bean
    StationMediaUploads stationMediaUploads(MediaProperties properties, Clock clock) {
        return "memory".equals(properties.storage())
                ? new FakeStationMediaUploads(properties.publicBaseUrl(), clock)
                : new S3StationMediaUploads(properties);
    }
}
