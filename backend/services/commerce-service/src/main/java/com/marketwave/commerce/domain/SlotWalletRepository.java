package com.marketwave.commerce.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface SlotWalletRepository extends JpaRepository<SlotWallet, SlotWallet.Key> {

    /** Creates the wallet if it does not exist yet; safe when two transactions race to do it. */
    @Modifying
    @Query(value = """
            INSERT INTO slot_wallets (user_id, category_id, credits, created_at, updated_at, version)
            VALUES (:userId, :categoryId, 0, now(), now(), 0)
            ON CONFLICT DO NOTHING""", nativeQuery = true)
    void ensureExists(UUID userId, int categoryId);

    /** {@code SELECT ... FOR UPDATE}: slot decisions for one person and category happen one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from SlotWallet w where w.id = :key")
    SlotWallet findLocked(SlotWallet.Key key);

    default SlotWallet lock(UUID userId, int categoryId) {
        ensureExists(userId, categoryId);
        return findLocked(new SlotWallet.Key(userId, categoryId));
    }

    List<SlotWallet> findByIdUserId(UUID userId);
}
