package com.marketwave.chat.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    Optional<Message> findBySenderIdAndClientMessageId(UUID senderId, UUID clientMessageId);

    /** Newest first, older than {@code beforeSeq} (keyset paging on the per-conversation number). */
    List<Message> findByConversationIdAndSeqLessThanOrderBySeqDesc(UUID conversationId, long beforeSeq, Limit limit);

    @Query("""
            select count(m) from Message m
            where m.conversationId = :conversationId and m.senderId <> :readerId and m.seq > :afterSeq
            """)
    long countFromOthersAfter(UUID conversationId, UUID readerId, long afterSeq);
}
