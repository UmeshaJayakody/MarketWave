package com.marketwave.chat.infrastructure.websocket;

import com.marketwave.chat.application.ChatProperties;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/**
 * STOMP over a plain WebSocket at {@code /ws} (the gateway forwards {@code /ws/**} here).
 * <p>
 * Each instance runs Spring's in-memory broker for the connections it holds; every user has
 * one private destination, {@code /user/queue/events}, and public topics carry what anyone may
 * watch ({@code /topic/auctions/{id}}). Instances do not share a broker:
 * events reach the right instance through Redis pub/sub (see RedisRealtimeChannel), which
 * keeps the hub horizontally scalable without running a full STOMP broker such as RabbitMQ.
 * Heartbeats every 20 seconds detect dead connections, so presence stays accurate.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSocketMessageBroker
public class WebSocketConfiguration implements WebSocketMessageBrokerConfigurer, DisposableBean {

    public static final String EVENTS_QUEUE = "/queue/events";

    private final ChatProperties properties;
    private final StompAuthentication authentication;
    private final ThreadPoolTaskScheduler heartbeats = new ThreadPoolTaskScheduler();

    public WebSocketConfiguration(ChatProperties properties, StompAuthentication authentication) {
        this.properties = properties;
        this.authentication = authentication;
        heartbeats.setPoolSize(1);
        heartbeats.setThreadNamePrefix("ws-heartbeat-");
        heartbeats.initialize();
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Browsers send Origin on the handshake; only the marketplace and dealer sites may connect.
        registry.addEndpoint("/ws").setAllowedOriginPatterns(properties.allowedOriginPatterns().toArray(String[]::new));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue", "/topic")
                .setHeartbeatValue(new long[]{20_000, 20_000})
                .setTaskScheduler(heartbeats);
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authentication);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        // Browsers only send small frames (typing); messages themselves go over HTTP.
        registration.setMessageSizeLimit(16 * 1024);
    }

    @Override
    public void destroy() {
        heartbeats.shutdown();
    }
}
