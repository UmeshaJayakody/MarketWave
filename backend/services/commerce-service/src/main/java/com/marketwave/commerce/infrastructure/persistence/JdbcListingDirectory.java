package com.marketwave.commerce.infrastructure.persistence;

import com.marketwave.commerce.application.port.ListingDirectory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Conditional upserts on {@code source_event_at}: older events lose to newer ones, whatever order they arrive in. */
@Repository
public class JdbcListingDirectory implements ListingDirectory {

    private final JdbcClient jdbc;

    public JdbcListingDirectory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Listing> find(UUID adId) {
        return jdbc.sql("""
                        SELECT ad_id, owner_id, store_id, title, slug, price, currency, image_url, live
                        FROM listings WHERE ad_id = :adId""")
                .param("adId", adId)
                .query((rs, row) -> new Listing(rs.getObject("ad_id", UUID.class), rs.getObject("owner_id", UUID.class),
                        rs.getObject("store_id", UUID.class), rs.getString("title"), rs.getString("slug"),
                        rs.getBigDecimal("price"), rs.getString("currency"), rs.getString("image_url"), rs.getBoolean("live")))
                .optional();
    }

    @Override
    public void live(Listing listing, Instant eventAt) {
        jdbc.sql("""
                        INSERT INTO listings (ad_id, owner_id, store_id, title, slug, price, currency, image_url, live, source_event_at)
                        VALUES (:adId, :ownerId, :storeId, :title, :slug, :price, :currency, :imageUrl, TRUE, :eventAt)
                        ON CONFLICT (ad_id) DO UPDATE SET
                            owner_id = EXCLUDED.owner_id, store_id = EXCLUDED.store_id, title = EXCLUDED.title,
                            slug = EXCLUDED.slug, price = EXCLUDED.price, currency = EXCLUDED.currency,
                            image_url = EXCLUDED.image_url, live = TRUE, source_event_at = EXCLUDED.source_event_at
                        WHERE listings.source_event_at < EXCLUDED.source_event_at""")
                .param("adId", listing.adId())
                .param("ownerId", listing.ownerId())
                .param("storeId", listing.storeId())
                .param("title", listing.title())
                .param("slug", listing.slug())
                .param("price", listing.price())
                .param("currency", listing.currency())
                .param("imageUrl", listing.imageUrl())
                .param("eventAt", java.sql.Timestamp.from(eventAt))
                .update();
    }

    @Override
    public void notLive(UUID adId, Instant eventAt) {
        // Only ads we know about: there is nothing to sell or bid on in one we never saw go live.
        jdbc.sql("""
                        UPDATE listings SET live = FALSE, source_event_at = :eventAt
                        WHERE ad_id = :adId AND source_event_at < :eventAt""")
                .param("adId", adId)
                .param("eventAt", java.sql.Timestamp.from(eventAt))
                .update();
    }
}
