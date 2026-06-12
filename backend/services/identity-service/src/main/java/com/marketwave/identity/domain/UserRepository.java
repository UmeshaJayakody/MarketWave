package com.marketwave.identity.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    /** Expects a normalized email (see {@link Emails#normalize}). */
    Optional<User> findByEmail(String email);

    /**
     * Locks the user's row until the transaction ends (call it before loading the user).
     * Sign-in uses it so concurrent attempts on one account run one after another: every
     * wrong password is counted (no lost updates weakening the lockout) and simultaneous
     * logins don't fail on the version. Plain SQL because JPA's pessimistic lock on this
     * entity becomes a separate "follow-on" lock query (the settings table is outer-joined),
     * which leaves the already-loaded, possibly stale state in place.
     */
    @Query(value = "select id from users where email = :email for update", nativeQuery = true)
    Optional<UUID> lockByEmail(String email);

    boolean existsByEmail(String email);
}
