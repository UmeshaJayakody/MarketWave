package com.marketwave.identity.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface OneTimeTokenRepository extends JpaRepository<OneTimeToken, UUID> {

    Optional<OneTimeToken> findByTokenHashAndPurpose(String tokenHash, OneTimeToken.Purpose purpose);

    Optional<OneTimeToken> findFirstByUserIdAndPurposeOrderByCreatedAtDesc(UUID userId, OneTimeToken.Purpose purpose);

    /** Issuing a new link invalidates older unused ones, so only the latest email works. */
    @Modifying
    @Query("""
            update OneTimeToken t set t.usedAt = :now
            where t.userId = :userId and t.purpose = :purpose and t.usedAt is null""")
    int invalidateUnused(UUID userId, OneTimeToken.Purpose purpose, Instant now);
}
