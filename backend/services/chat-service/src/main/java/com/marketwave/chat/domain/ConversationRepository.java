package com.marketwave.chat.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository extends JpaRepository<Conversation, UUID>, JpaSpecificationExecutor<Conversation> {

    Optional<Conversation> findBySubjectAndAdIdAndBuyerId(Conversation.Subject subject, UUID adId, UUID buyerId);

    /** {@code SELECT ... FOR UPDATE}: appends and reads on one conversation run one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Conversation c where c.id = :id")
    Optional<Conversation> findByIdForUpdate(UUID id);

    long countByBuyerIdAndCreatedAtAfter(UUID buyerId, Instant since);

    @Query("""
            select count(c) from Conversation c
            where (c.buyerId = :userId and c.buyerUnread > 0) or (c.sellerId = :userId and c.sellerUnread > 0)
            """)
    long countWithUnread(UUID userId);

    @Query("select c from Conversation c where c.buyerId = :userId or c.sellerId = :userId")
    List<Conversation> findAllWithParticipant(UUID userId);
}
