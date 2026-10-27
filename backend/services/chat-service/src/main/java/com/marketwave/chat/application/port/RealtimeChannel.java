package com.marketwave.chat.application.port;

import com.marketwave.chat.application.realtime.Delivery;
import com.marketwave.chat.application.realtime.RealtimeEvent;

import java.util.List;

/**
 * Pushes events to users' open connections, wherever they are: a user's WebSocket may be held
 * by any hub instance, so the implementation broadcasts to all instances and each one delivers
 * to the users it holds. Fire-and-forget: a user who is offline loads the same data over HTTP
 * when they come back.
 */
public interface RealtimeChannel {

    void deliver(List<Delivery> deliveries);

    /** To everyone subscribed to a public topic, on every hub instance. */
    void broadcast(String destination, RealtimeEvent event);
}
