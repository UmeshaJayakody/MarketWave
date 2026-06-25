package com.marketwave.site.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public interface StoreRepository extends JpaRepository<Store, UUID>, JpaSpecificationExecutor<Store> {

    /** Handles are stored lower-case; look them up the same way (a varchar parameter compares citext as text). */
    Optional<Store> findByHandle(String handle);

    default Optional<Store> findByHandleIgnoringCase(String handle) {
        return findByHandle(handle.strip().toLowerCase(Locale.ROOT));
    }

    boolean existsByHandle(String handle);
}
