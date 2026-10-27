package com.marketwave.identity.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SigningKeyRepository extends JpaRepository<SigningKey, String> {

    /** Keys still published in the JWKS, newest first; the first one signs new tokens. */
    List<SigningKey> findByRetiredAtIsNullOrderByCreatedAtDesc();
}
