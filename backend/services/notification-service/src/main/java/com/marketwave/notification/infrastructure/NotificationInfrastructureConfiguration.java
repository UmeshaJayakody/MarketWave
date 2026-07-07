package com.marketwave.notification.infrastructure;

import com.marketwave.commons.events.Topics;
import com.marketwave.notification.application.NotificationProperties;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(NotificationProperties.class)
public class NotificationInfrastructureConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    NewTopic notificationEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                                     @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.NOTIFICATION_EVENTS).partitions(partitions).replicas(replicas).build();
    }
}
