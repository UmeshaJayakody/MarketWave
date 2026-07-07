package com.marketwave.chat.domain;

import com.marketwave.commons.core.id.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

/**
 * One message, numbered within its conversation. Immutable once sent, so it has no version
 * column; {@link Persistable} tells Spring Data it is new, so saving it is a plain INSERT
 * rather than a SELECT followed by an INSERT (this is the hot write path).
 */
@Entity
@Table(name = "messages")
public class Message implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "conversation_id", nullable = false, updatable = false)
    private UUID conversationId;

    @Column(name = "seq", nullable = false, updatable = false)
    private long seq;

    @Column(name = "sender_id", nullable = false, updatable = false)
    private UUID senderId;

    @Column(name = "client_message_id", nullable = false, updatable = false)
    private UUID clientMessageId;

    @Column(name = "body", nullable = false, updatable = false)
    private String body;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    @Transient
    private boolean stored;

    protected Message() {
    }

    Message(UUID conversationId, long seq, UUID senderId, UUID clientMessageId, String body, Instant sentAt) {
        this.id = UuidV7.generate();
        this.conversationId = conversationId;
        this.seq = seq;
        this.senderId = senderId;
        this.clientMessageId = clientMessageId;
        this.body = body;
        this.sentAt = sentAt;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        stored = true;
    }

    @Override
    public boolean isNew() {
        return !stored;
    }

    @Override
    public UUID getId() { return id; }
    public UUID getConversationId() { return conversationId; }
    public long getSeq() { return seq; }
    public UUID getSenderId() { return senderId; }
    public UUID getClientMessageId() { return clientMessageId; }
    public String getBody() { return body; }
    public Instant getSentAt() { return sentAt; }
}
