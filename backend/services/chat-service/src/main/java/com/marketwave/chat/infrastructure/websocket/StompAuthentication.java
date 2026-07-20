package com.marketwave.chat.infrastructure.websocket;

import com.marketwave.commons.security.RolesJwtAuthenticationConverter;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Authenticates STOMP connections and limits what they may do.
 * <ul>
 *   <li><b>CONNECT</b> must carry {@code Authorization: Bearer <access token>}; it is verified
 *       locally against identity-service's keys, exactly like an HTTP request, and the user
 *       becomes the connection's principal (its name is the user ID).</li>
 *   <li><b>SUBSCRIBE</b> only to your own queue ({@code /user/queue/...}), or to a public topic
 *       ({@code /topic/auctions/{id}}); nobody can listen to someone else's conversations.</li>
 *   <li><b>SEND</b> only to {@code /app/...}, and only while the token is unexpired; after
 *       that the client reconnects with a fresh one.</li>
 * </ul>
 */
@Component
public class StompAuthentication implements ChannelInterceptor {

    static final String EXPIRES_AT = "mw.tokenExpiresAt";
    private static final Pattern AUCTION_TOPIC = Pattern.compile("/topic/auctions/[0-9a-f-]{36}");

    private final JwtDecoder jwtDecoder;
    private final RolesJwtAuthenticationConverter converter;
    private final Clock clock;

    public StompAuthentication(JwtDecoder jwtDecoder, RolesJwtAuthenticationConverter converter, Clock clock) {
        this.jwtDecoder = jwtDecoder;
        this.converter = converter;
        this.clock = clock;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor stomp = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (stomp == null || stomp.getCommand() == null) {
            return message; // heartbeats
        }
        StompCommand command = stomp.getCommand();
        if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
            Jwt jwt = decode(stomp.getFirstNativeHeader("Authorization"));
            AbstractAuthenticationToken user = converter.convert(jwt);
            stomp.setUser(user);
            sessionAttributes(stomp).put(EXPIRES_AT, jwt.getExpiresAt());
        } else if (command == StompCommand.SUBSCRIBE) {
            requireLiveSession(stomp);
            if (!subscribable(stomp.getDestination())) {
                throw new MessagingException("You can only subscribe to your own queue or a public topic");
            }
        } else if (command == StompCommand.SEND) {
            requireLiveSession(stomp);
            if (stomp.getDestination() == null || !stomp.getDestination().startsWith("/app/")) {
                throw new MessagingException("Unknown destination");
            }
        }
        return message;
    }

    /** Your own queue, or a public topic of something anyone may watch. */
    private static boolean subscribable(String destination) {
        return destination != null
                && (destination.startsWith("/user/queue/") || AUCTION_TOPIC.matcher(destination).matches());
    }

    private Jwt decode(String header) {
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new BadCredentialsException("CONNECT needs an Authorization: Bearer header");
        }
        try {
            return jwtDecoder.decode(header.substring(7).strip());
        } catch (JwtException e) {
            throw new BadCredentialsException("Invalid or expired access token", e);
        }
    }

    private void requireLiveSession(StompHeaderAccessor stomp) {
        if (stomp.getUser() == null) {
            throw new BadCredentialsException("Not connected");
        }
        Object expiresAt = sessionAttributes(stomp).get(EXPIRES_AT);
        if (expiresAt instanceof Instant expiry && clock.instant().isAfter(expiry)) {
            throw new BadCredentialsException("Access token expired; reconnect with a new one");
        }
    }

    private static Map<String, Object> sessionAttributes(StompHeaderAccessor stomp) {
        Map<String, Object> attributes = stomp.getSessionAttributes();
        if (attributes == null) {
            throw new MessagingException("No WebSocket session");
        }
        return attributes;
    }
}
