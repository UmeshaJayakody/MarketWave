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
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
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
import java.time.Clock;
import java.util.Map;

/**
 * Event infrastructure for services that publish or consume domain events: outbox
 * publisher + relay, idempotent-consumer support, ShedLock leader election for scheduled
 * jobs, and Kafka retry/dead-letter handling.
 * <p>
 * Events always travel as String keys and JSON String values. The producer and listener
 * factory here set their serializers explicitly instead of trusting the global
 * {@code spring.kafka.*} defaults, because other libraries on the classpath change those
 * (the Spring Cloud Stream binder used by Cloud Bus switches them to byte arrays).
 * Listeners opt in with {@code @KafkaListener(containerFactory = LISTENER_CONTAINER_FACTORY)}.
 */
@AutoConfiguration(afterName = {
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration"})
@ConditionalOnBean(DataSource.class)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT5M")
@EnableConfigurationProperties(OutboxProperties.class)
public class EventsAutoConfiguration {

    public static final String KAFKA_TEMPLATE = "eventKafkaTemplate";
    public static final String LISTENER_CONTAINER_FACTORY = "eventListenerContainerFactory";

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

    /** Idempotent producer (acks=all), String key/value; only injected where asked for by name. */
    @Bean(name = KAFKA_TEMPLATE, defaultCandidate = false)
    KafkaTemplate<String, String> eventKafkaTemplate(KafkaProperties kafkaProperties) {
        Map<String, Object> config = kafkaProperties.buildProducerProperties();
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.ACKS_CONFIG, "all");
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        KafkaTemplate<String, String> template = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(config));
        template.setObservationEnabled(true);
        return template;
    }

    /**
     * Listener factory for event consumers: String values, manual offset commits after the
     * listener returns, observation for tracing, and retry-then-dead-letter on failure.
     */
    @Bean(name = LISTENER_CONTAINER_FACTORY)
    ConcurrentKafkaListenerContainerFactory<String, String> eventListenerContainerFactory(
            KafkaProperties kafkaProperties,
            @Qualifier(KAFKA_TEMPLATE) KafkaTemplate<String, String> kafkaTemplate,
            @Value("${spring.application.name}") String applicationName,
            @Value("${marketwave.events.listeners-enabled:true}") boolean listenersEnabled) {
        Map<String, Object> config = kafkaProperties.buildConsumerProperties();
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        config.putIfAbsent(ConsumerConfig.GROUP_ID_CONFIG, applicationName);
        config.putIfAbsent(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        ConcurrentKafkaListenerContainerFactory<String, String> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(new DefaultKafkaConsumerFactory<>(config));
        factory.setCommonErrorHandler(retryThenDeadLetter(kafkaTemplate));
        factory.getContainerProperties().setObservationEnabled(true);
        // Tests without a broker switch consumers off instead of letting them retry connecting forever.
        factory.setAutoStartup(listenersEnabled);
        return factory;
    }

    @Bean
    @ConditionalOnProperty(name = "marketwave.outbox.relay-enabled", havingValue = "true", matchIfMissing = true)
    OutboxRelay outboxRelay(OutboxStore store, @Qualifier(KAFKA_TEMPLATE) KafkaTemplate<String, String> kafka,
                            JsonMapper jsonMapper, OutboxTracing tracing, OutboxProperties properties,
                            ObjectProvider<MeterRegistry> meterRegistry) {
        meterRegistry.ifAvailable(registry -> Gauge.builder("marketwave.outbox.pending", store, OutboxStore::pendingCount)
                .description("Outbox events not yet relayed to Kafka")
                .register(registry));
        return new OutboxRelay(store, kafka, jsonMapper, tracing, properties, Clock.systemUTC());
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
    static DefaultErrorHandler retryThenDeadLetter(KafkaTemplate<String, String> kafkaTemplate) {
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(500);
        backOff.setMultiplier(2.0);
        DefaultErrorHandler handler = new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafkaTemplate), backOff);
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
