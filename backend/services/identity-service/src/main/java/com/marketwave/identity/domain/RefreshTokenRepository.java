package com.marketwave.identity.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    /**
     * Row lock ({@code SELECT ... FOR UPDATE}) so two concurrent refreshes with the same token
     * are serialized: the second one sees the first one's rotation instead of racing it.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RefreshToken t where t.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now where t.familyId = :familyId and t.revokedAt is null")
    int revokeFamily(UUID familyId, Instant now);

    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.revokedAt is null")
    int revokeAllForUser(UUID userId, Instant now);

    @Modifying
    @Query("""
            update RefreshToken t set t.revokedAt = :now
            where t.userId = :userId and t.revokedAt is null and t.familyId <> :keepFamilyId""")
    int revokeAllForUserExceptFamily(UUID userId, UUID keepFamilyId, Instant now);

    /** One active token per live session (the latest of each family). */
    @Query("""
            select t from RefreshToken t
            where t.userId = :userId and t.revokedAt is null and t.expiresAt > :now
            order by t.createdAt desc""")
    List<RefreshToken> findActiveSessions(UUID userId, Instant now);
}
