package com.marketwave.chat.application.realtime;

import com.marketwave.chat.application.port.RealtimeChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Pushes realtime events only after the transaction that produced them commits: a browser
 * must never be told about a message that then rolls back. Outside a transaction (typing)
 * they go out straight away. Failures are logged, not thrown: the write already succeeded,
 * and clients catch up over HTTP when they reconnect.
 */
@Component
public class RealtimeDispatcher {

    private static final Logger log = LoggerFactory.getLogger(RealtimeDispatcher.class);

    private final RealtimeChannel channel;

    public RealtimeDispatcher(RealtimeChannel channel) {
        this.channel = channel;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(Delivery.Batch batch) {
        try {
            channel.deliver(batch.deliveries());
        } catch (RuntimeException e) {
            log.warn("Could not push {} realtime event(s): {}", batch.deliveries().size(), e.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(Delivery.Broadcast broadcast) {
        try {
            channel.broadcast(broadcast.destination(), broadcast.event());
        } catch (RuntimeException e) {
            log.warn("Could not push to {}: {}", broadcast.destination(), e.getMessage());
        }
    }
}
