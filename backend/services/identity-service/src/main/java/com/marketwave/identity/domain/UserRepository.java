package com.marketwave.identity.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    /** Expects a normalized email (see {@link Emails#normalize}). */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
