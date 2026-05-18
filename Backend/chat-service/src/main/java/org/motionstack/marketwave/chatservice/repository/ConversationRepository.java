package org.motionstack.marketwave.chatservice.repository;

import org.motionstack.marketwave.chatservice.model.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ConversationRepository extends JpaRepository<Conversation, UUID> {
    @Query("SELECT c FROM Conversation c WHERE c.buyerId = :userId OR c.sellerId = :userId ORDER BY c.lastMessageAt DESC NULLS LAST")
    List<Conversation> findByParticipant(UUID userId);

    Optional<Conversation> findByBuyerIdAndSellerIdAndAdId(UUID buyerId, UUID sellerId, UUID adId);
}
