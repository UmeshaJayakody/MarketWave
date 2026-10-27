package com.marketwave.notification.infrastructure;

import com.marketwave.commons.events.Topics;
import com.marketwave.commons.mail.MailRenderer;
import com.marketwave.commons.mail.MailSender;
import com.marketwave.notification.application.NotificationProperties;
import com.marketwave.notification.application.port.DealerSites;
import com.marketwave.notification.infrastructure.sites.SiteServiceDealerSites;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.time.Clock;
import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(NotificationProperties.class)
public class NotificationInfrastructureConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Calls to other services: names like {@code http://site-service} resolve through Eureka. Not a
     * default candidate, so other HTTP clients (the Eureka client itself) keep reaching real hosts.
     */
    @Bean(defaultCandidate = false)
    @LoadBalanced
    RestClient.Builder loadBalancedRestClientBuilder() {
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(1));
        timeouts.setReadTimeout(Duration.ofSeconds(2));
        return RestClient.builder().requestFactory(timeouts);
    }

    @Bean
    DealerSites dealerSites(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                            @Value("${marketwave.clients.site-url:http://site-service}") String baseUrl,
                            NotificationProperties properties, Clock clock) {
        RestClient client = builder.clone().baseUrl(baseUrl).build();
        SiteServiceDealerSites.SitesApi api = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client)).build()
                .createClient(SiteServiceDealerSites.SitesApi.class);
        return new SiteServiceDealerSites(api, properties.siteUrl(), clock);
    }

    /** Emails in one layout (commons-mail), from {@code mail-from}; {@code company} signs the footer. */
    @Bean
    MailSender emailSender(JavaMailSender mail, NotificationProperties properties, Clock clock,
                          @Value("${marketwave.mail.company:Motionstack}") String company) {
        return new MailSender(mail, new MailRenderer(company, properties.frontendUrl(), clock), properties.mailFrom());
    }

    @Bean
    NewTopic notificationEventsTopic(@Value("${marketwave.kafka.partitions:3}") int partitions,
                                     @Value("${marketwave.kafka.replication-factor:1}") short replicas) {
        return TopicBuilder.name(Topics.NOTIFICATION_EVENTS).partitions(partitions).replicas(replicas).build();
    }
}
