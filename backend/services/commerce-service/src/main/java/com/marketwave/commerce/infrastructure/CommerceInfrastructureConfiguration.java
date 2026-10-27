package com.marketwave.commerce.infrastructure;

import com.marketwave.commerce.application.CommerceProperties;
import com.marketwave.commerce.application.port.PaymentGateway;
import com.marketwave.commerce.infrastructure.payhere.MockPaymentGateway;
import com.marketwave.commerce.infrastructure.payhere.PayHereGateway;
import com.marketwave.commons.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CommerceProperties.class)
public class CommerceInfrastructureConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    NewTopic commerceEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                                 @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.COMMERCE_EVENTS).partitions(partitions).replicas(replicas).build();
    }

    /** Strategy chosen by configuration; PAYHERE refuses to start without merchant credentials. */
    @Bean
    PaymentGateway paymentGateway(CommerceProperties properties) {
        return switch (properties.gateway()) {
            case "PAYHERE" -> new PayHereGateway(properties.payhere().checkoutUrl(), properties.payhere().merchantId(),
                    properties.payhere().merchantSecret(), properties.frontendUrl(), properties.publicApiUrl());
            case "MOCK" -> new MockPaymentGateway(properties.frontendUrl(), properties.publicApiUrl());
            default -> throw new IllegalStateException("Unknown payment gateway " + properties.gateway());
        };
    }
}
