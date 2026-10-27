package com.marketwave.site.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StoreMemberRepository extends JpaRepository<StoreMember, StoreMember.Key> {

    List<StoreMember> findByIdUserId(UUID userId);

    default Optional<StoreMember> find(UUID storeId, UUID userId) {
        return findById(new StoreMember.Key(storeId, userId));
    }

    long countByIdUserIdAndRole(UUID userId, StoreRole role);
}
