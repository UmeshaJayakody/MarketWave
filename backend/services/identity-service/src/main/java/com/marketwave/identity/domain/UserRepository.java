package com.marketwave.identity.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmailAndSiteIdIsNull(String email);

    Optional<User> findByEmailAndSiteId(String email, UUID siteId);

    boolean existsByEmailAndSiteIdIsNull(String email);

    boolean existsByEmailAndSiteId(String email, UUID siteId);

    /**
     * The account with this email on MarketWave ({@code siteId} null) or on one dealer's website:
     * the same email can have one of each. Expects a normalized email (see {@link Emails#normalize}).
     */
    default Optional<User> findByEmail(UUID siteId, String email) {
        return siteId == null ? findByEmailAndSiteIdIsNull(email) : findByEmailAndSiteId(email, siteId);
    }

    default boolean existsByEmail(UUID siteId, String email) {
        return siteId == null ? existsByEmailAndSiteIdIsNull(email) : existsByEmailAndSiteId(email, siteId);
    }

    /**
     * Locks the user's row until the transaction ends (call it before loading the user).
     * Sign-in uses it so concurrent attempts on one account run one after another: every
     * wrong password is counted (no lost updates weakening the lockout) and simultaneous
     * logins don't fail on the version. Plain SQL because JPA's pessimistic lock on this
     * entity becomes a separate "follow-on" lock query (the settings table is outer-joined),
     * which leaves the already-loaded, possibly stale state in place.
     */
    default void lockByEmail(UUID siteId, String email) {
        if (siteId == null) {
            lockMarketWaveUser(email);
        } else {
            lockSiteUser(email, siteId);
        }
    }

    @Query(value = "select id from users where email = :email and site_id is null for update", nativeQuery = true)
    Optional<UUID> lockMarketWaveUser(String email);

    @Query(value = "select id from users where email = :email and site_id = :siteId for update", nativeQuery = true)
    Optional<UUID> lockSiteUser(String email, UUID siteId);
}
