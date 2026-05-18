package org.motionstack.marketwave.authservice.repository;

import org.motionstack.marketwave.authservice.entity.User;
import org.motionstack.marketwave.authservice.entity.UserToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserTokenRepository extends JpaRepository<UserToken, UUID> {
    Optional<UserToken> findByToken(String token);
    void deleteByUser(User user);
    void deleteByToken(String token);

    @Modifying
    @Query("DELETE FROM UserToken t WHERE t.type = :type AND t.user = :user")
    void deleteByUserAndType(User user, UserToken.Type type);

    @Modifying
    @Query("DELETE FROM UserToken t WHERE t.expiresAt < :now")
    void deleteExpiredTokens(Instant now);
}
