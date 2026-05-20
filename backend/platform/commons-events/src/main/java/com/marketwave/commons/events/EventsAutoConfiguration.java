package com.marketwave.commons.events;

import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.ProcessedEventStore;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.commons.events.outbox.MicrometerOutboxTracing;
import com.marketwave.commons.events.outbox.OutboxDomainEventPublisher;
import com.marketwave.commons.events.outbox.OutboxProperties;
import com.marketwave.commons.events.outbox.OutboxRelay;
import com.marketwave.commons.events.outbox.OutboxStore;
import com.marketwave.commons.events.outbox.OutboxTracing;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.tracing.Tracer;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;

/**
 * Event infrastructure for services that publish or consume domain events: outbox
 * publisher + relay, idempotent-consumer support, ShedLock leader election for scheduled
 * jobs, and Kafka retry/dead-letter handling.
 */
@AutoConfiguration(afterName = {
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration"})
@ConditionalOnBean(DataSource.class)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT5M")
@EnableConfigurationProperties(OutboxProperties.class)
public class EventsAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    LockProvider shedLockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .usingDbTime()
                .build());
    }

    @Bean
    OutboxStore outboxStore(DataSource dataSource) {
        return new OutboxStore(JdbcClient.create(dataSource));
    }

    @Bean
    @ConditionalOnMissingBean
    OutboxTracing outboxTracing() {
        return OutboxTracing.NOOP;
    }

    @Bean
    @ConditionalOnMissingBean
    DomainEventPublisher domainEventPublisher(OutboxStore store, JsonMapper jsonMapper, OutboxTracing tracing) {
        return new OutboxDomainEventPublisher(store, jsonMapper, tracing);
    }

    @Bean
    @ConditionalOnProperty(name = "marketwave.outbox.relay-enabled", havingValue = "true", matchIfMissing = true)
    OutboxRelay outboxRelay(OutboxStore store, KafkaTemplate<String, String> kafka, JsonMapper jsonMapper,
                            OutboxTracing tracing, OutboxProperties properties,
                            ObjectProvider<MeterRegistry> meterRegistry) {
        meterRegistry.ifAvailable(registry -> Gauge.builder("marketwave.outbox.pending", store, OutboxStore::pendingCount)
                .description("Outbox events not yet relayed to Kafka")
                .register(registry));
        return new OutboxRelay(store, kafka, jsonMapper, tracing, properties);
    }

    @Bean
    ProcessedEventStore processedEventStore(DataSource dataSource) {
        return new ProcessedEventStore(JdbcClient.create(dataSource));
    }

    @Bean
    EventHandlerSupport eventHandlerSupport(ProcessedEventStore store, PlatformTransactionManager transactionManager,
                                            JsonMapper jsonMapper) {
        return new EventHandlerSupport(store, new TransactionTemplate(transactionManager), jsonMapper);
    }

    /**
     * Retries a failing record 3 times with exponential backoff (0.5s, 1s, 2s), then parks
     * it on {@code <topic>-dlt} so one poison message cannot block its partition forever.
     * Malformed messages skip the retries.
     */
    @Bean
    @ConditionalOnMissingBean
    DefaultErrorHandler kafkaErrorHandler(KafkaOperations<String, String> kafkaOperations) {
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(500);
        backOff.setMultiplier(2.0);
        DefaultErrorHandler handler = new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafkaOperations), backOff);
        handler.addNotRetryableExceptions(NonRetryableEventException.class, JacksonException.class);
        return handler;
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Tracer.class)
    @ConditionalOnBean(Tracer.class)
    static class TracingConfiguration {

        @Bean
        OutboxTracing micrometerOutboxTracing(Tracer tracer) {
            return new MicrometerOutboxTracing(tracer);
        }
    }
}
