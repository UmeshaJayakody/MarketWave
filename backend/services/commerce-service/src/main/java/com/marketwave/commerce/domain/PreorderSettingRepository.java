package com.marketwave.commerce.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PreorderSettingRepository extends JpaRepository<PreorderSetting, UUID> {

    /**
     * The ad's settings, locked until the transaction ends: registrations for one ad queue up
     * here, so counting the places taken and adding one more can't overbook.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PreorderSetting s where s.adId = :adId")
    Optional<PreorderSetting> findForUpdate(UUID adId);

    /** Makes the default row if there is none, so there is always a row to lock. */
    @Modifying
    @Query(value = """
            INSERT INTO preorder_settings (ad_id, open, places, updated_at)
            VALUES (:adId, TRUE, :places, :at)
            ON CONFLICT (ad_id) DO NOTHING""", nativeQuery = true)
    void insertIfMissing(UUID adId, int places, Instant at);
}
