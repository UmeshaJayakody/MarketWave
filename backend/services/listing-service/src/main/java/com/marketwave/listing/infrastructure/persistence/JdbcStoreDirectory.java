package com.marketwave.listing.infrastructure.persistence;

import com.marketwave.listing.application.port.StoreDirectory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcStoreDirectory implements StoreDirectory {

    private final JdbcClient jdbc;

    public JdbcStoreDirectory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean canPostAds(UUID storeId, UUID userId) {
        return jdbc.sql("SELECT count(*) FROM store_members WHERE store_id = :store AND user_id = :user AND role IN ('OWNER', 'MANAGER')")
                .param("store", storeId)
                .param("user", userId)
                .query(Long.class).single() > 0;
    }

    @Override
    public Optional<StoreRef> find(UUID storeId) {
        return jdbc.sql("SELECT id, handle, name, logo_url, city FROM stores WHERE id = :id")
                .param("id", storeId)
                .query((rs, rowNum) -> new StoreRef(rs.getObject("id", UUID.class), rs.getString("handle"),
                        rs.getString("name"), rs.getString("logo_url"), rs.getString("city")))
                .optional();
    }

    @Override
    public void saveStore(StoreRef store) {
        jdbc.sql("""
                        INSERT INTO stores (id, handle, name, logo_url, city, updated_at)
                        VALUES (:id, :handle, :name, :logo, :city, now())
                        ON CONFLICT (id) DO UPDATE SET handle = EXCLUDED.handle, name = EXCLUDED.name,
                            logo_url = EXCLUDED.logo_url, city = EXCLUDED.city, updated_at = now()
                        """)
                .param("id", store.id()).param("handle", store.handle()).param("name", store.name())
                .param("logo", store.logoUrl()).param("city", store.city())
                .update();
    }

    @Override
    public void saveMember(UUID storeId, UUID userId, String role) {
        jdbc.sql("""
                        INSERT INTO store_members (store_id, user_id, role) VALUES (:store, :user, :role)
                        ON CONFLICT (store_id, user_id) DO UPDATE SET role = EXCLUDED.role
                        """)
                .param("store", storeId).param("user", userId).param("role", role)
                .update();
    }
}
