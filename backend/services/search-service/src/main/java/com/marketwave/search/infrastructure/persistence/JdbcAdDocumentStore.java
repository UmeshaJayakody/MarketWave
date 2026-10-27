package com.marketwave.search.infrastructure.persistence;

import com.marketwave.search.application.port.AdDocumentStore;
import com.marketwave.search.domain.AdDocument;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The read model is written with plain SQL: it needs PostGIS geography, a computed tsvector
 * and conditional upserts, none of which an ORM adds value to on the query side of CQRS.
 */
@Repository
public class JdbcAdDocumentStore implements AdDocumentStore {

    private static final String COLUMNS = """
            slug, owner_id, store_id, title, category_id, category_slug, category_name, brand_id, brand_slug,
            brand_name, model_id, model_slug, model_name, body_type_id, body_type_slug, body_type_name,
            manufacture_year, registration_year, mileage_km, fuel_type, transmission, condition, engine_cc, color,
            features, price, currency, negotiable, country, city, location, location_source, cover_image_url,
            photo_count, published_at, expires_at, availability, expected_arrival, origin_country, embedding_input,
            search_vector""";

    private static final String UPSERT = """
            INSERT INTO ad_documents (ad_id, live, source_event_at, indexed_at, %s)
            VALUES (:adId, TRUE, :eventAt, now(),
                    :slug, :ownerId, :storeId, :title, :categoryId, :categorySlug, :categoryName, :brandId, :brandSlug,
                    :brandName, :modelId, :modelSlug, :modelName, :bodyTypeId, :bodyTypeSlug, :bodyTypeName,
                    :manufactureYear, :registrationYear, :mileageKm, :fuelType, :transmission, :condition, :engineCc,
                    :color, CAST(:features AS text[]), :price, :currency, :negotiable, :country, :city,
                    ST_SetSRID(ST_MakePoint(CAST(:lng AS float8), CAST(:lat AS float8)), 4326)::geography,
                    :locationSource, :coverImageUrl, :photoCount,
                    :publishedAt, :expiresAt, :availability, :expectedArrival, :originCountry, :embeddingInput,
                    setweight(to_tsvector('english', unaccent(coalesce(CAST(:title AS text), ''))), 'A')
                    || setweight(to_tsvector('english', unaccent(concat_ws(' ', CAST(:brandName AS text),
                           CAST(:modelName AS text), CAST(:bodyTypeName AS text)))), 'A')
                    || setweight(to_tsvector('english', unaccent(concat_ws(' ', CAST(:city AS text),
                           CAST(:categoryName AS text), CAST(:manufactureYear AS text)))), 'B')
                    || setweight(to_tsvector('english', unaccent(concat_ws(' ', CAST(:description AS text),
                           CAST(:color AS text)))), 'C'))
            ON CONFLICT (ad_id) DO UPDATE SET
                live = TRUE, source_event_at = EXCLUDED.source_event_at, indexed_at = now(),
                slug = EXCLUDED.slug, owner_id = EXCLUDED.owner_id, store_id = EXCLUDED.store_id,
                title = EXCLUDED.title, category_id = EXCLUDED.category_id, category_slug = EXCLUDED.category_slug,
                category_name = EXCLUDED.category_name, brand_id = EXCLUDED.brand_id,
                brand_slug = EXCLUDED.brand_slug, brand_name = EXCLUDED.brand_name, model_id = EXCLUDED.model_id,
                model_slug = EXCLUDED.model_slug, model_name = EXCLUDED.model_name,
                body_type_id = EXCLUDED.body_type_id, body_type_slug = EXCLUDED.body_type_slug,
                body_type_name = EXCLUDED.body_type_name, manufacture_year = EXCLUDED.manufacture_year,
                registration_year = EXCLUDED.registration_year, mileage_km = EXCLUDED.mileage_km,
                fuel_type = EXCLUDED.fuel_type, transmission = EXCLUDED.transmission,
                condition = EXCLUDED.condition, engine_cc = EXCLUDED.engine_cc, color = EXCLUDED.color,
                features = EXCLUDED.features, price = EXCLUDED.price, currency = EXCLUDED.currency,
                negotiable = EXCLUDED.negotiable, country = EXCLUDED.country, city = EXCLUDED.city,
                location = EXCLUDED.location, location_source = EXCLUDED.location_source,
                cover_image_url = EXCLUDED.cover_image_url, photo_count = EXCLUDED.photo_count,
                published_at = EXCLUDED.published_at, expires_at = EXCLUDED.expires_at,
                availability = EXCLUDED.availability, expected_arrival = EXCLUDED.expected_arrival,
                origin_country = EXCLUDED.origin_country,
                search_vector = EXCLUDED.search_vector,
                -- An edited text needs a new vector; until the job makes one, the ad is found by keywords.
                -- (Every expression here reads the row as it was before this update.)
                embedding = CASE WHEN ad_documents.embedding_input IS DISTINCT FROM EXCLUDED.embedding_input
                                 THEN NULL ELSE ad_documents.embedding END,
                embedding_model = CASE WHEN ad_documents.embedding_input IS DISTINCT FROM EXCLUDED.embedding_input
                                       THEN NULL ELSE ad_documents.embedding_model END,
                embedding_input = EXCLUDED.embedding_input
            WHERE ad_documents.source_event_at < EXCLUDED.source_event_at
            """.formatted(COLUMNS);

    private final JdbcClient jdbc;

    public JdbcAdDocumentStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean upsert(AdDocument document, Instant eventAt) {
        Map<String, Object> params = new HashMap<>();
        params.put("adId", document.adId());
        params.put("eventAt", Timestamp.from(eventAt));
        params.put("slug", document.slug());
        params.put("ownerId", document.ownerId());
        params.put("storeId", document.storeId());
        params.put("title", document.title());
        params.put("description", document.description());
        params.put("categoryId", document.categoryId());
        params.put("categorySlug", document.categorySlug());
        params.put("categoryName", document.categoryName());
        params.put("brandId", document.brandId());
        params.put("brandSlug", document.brandSlug());
        params.put("brandName", document.brandName());
        params.put("modelId", document.modelId());
        params.put("modelSlug", document.modelSlug());
        params.put("modelName", document.modelName());
        params.put("bodyTypeId", document.bodyTypeId());
        params.put("bodyTypeSlug", document.bodyTypeSlug());
        params.put("bodyTypeName", document.bodyTypeName());
        params.put("manufactureYear", document.manufactureYear());
        params.put("registrationYear", document.registrationYear());
        params.put("mileageKm", document.mileageKm());
        params.put("fuelType", document.fuelType());
        params.put("transmission", document.transmission());
        params.put("condition", document.condition());
        params.put("engineCc", document.engineCc());
        params.put("color", document.color());
        params.put("features", document.features().toArray(String[]::new));
        params.put("price", document.price());
        params.put("currency", document.currency());
        params.put("negotiable", document.negotiable());
        params.put("country", document.country());
        params.put("city", document.city());
        // Null coordinates give a null point: ST_MakePoint is strict.
        params.put("lat", document.location() == null ? null : document.location().latitude());
        params.put("lng", document.location() == null ? null : document.location().longitude());
        params.put("locationSource", document.locationSource() == null ? null : document.locationSource().name());
        params.put("coverImageUrl", document.coverImageUrl());
        params.put("photoCount", document.photoCount());
        params.put("publishedAt", document.publishedAt() == null ? null : Timestamp.from(document.publishedAt()));
        params.put("expiresAt", document.expiresAt() == null ? null : Timestamp.from(document.expiresAt()));
        params.put("availability", document.availability());
        params.put("expectedArrival", document.expectedArrival());
        params.put("originCountry", document.originCountry());
        params.put("embeddingInput", document.embeddingInput());
        return jdbc.sql(UPSERT).params(params).update() == 1;
    }

    @Override
    public boolean tombstone(UUID adId, Instant eventAt) {
        return jdbc.sql("""
                        INSERT INTO ad_documents (ad_id, live, source_event_at) VALUES (:adId, FALSE, :eventAt)
                        ON CONFLICT (ad_id) DO UPDATE SET live = FALSE, source_event_at = EXCLUDED.source_event_at,
                                                         indexed_at = now()
                        WHERE ad_documents.source_event_at < EXCLUDED.source_event_at
                        """)
                .param("adId", adId)
                .param("eventAt", Timestamp.from(eventAt))
                .update() == 1;
    }

    @Override
    public boolean preorderCapacity(UUID adId, int places, int registered, boolean open, Instant eventAt) {
        return jdbc.sql("""
                        INSERT INTO preorder_capacity (ad_id, places, registered, open, source_event_at)
                        VALUES (:adId, :places, :registered, :open, :eventAt)
                        ON CONFLICT (ad_id) DO UPDATE SET places = EXCLUDED.places, registered = EXCLUDED.registered,
                                                         open = EXCLUDED.open, source_event_at = EXCLUDED.source_event_at
                        WHERE preorder_capacity.source_event_at < EXCLUDED.source_event_at
                        """)
                .param("adId", adId)
                .param("places", places)
                .param("registered", registered)
                .param("open", open)
                .param("eventAt", Timestamp.from(eventAt))
                .update() == 1;
    }

    @Override
    public List<PendingEmbedding> pendingEmbeddings(String model, int limit) {
        return jdbc.sql("""
                        SELECT ad_id, embedding_input FROM ad_documents
                        WHERE live AND embedding_input IS NOT NULL
                          AND (embedding IS NULL OR embedding_model IS DISTINCT FROM :model)
                        ORDER BY published_at DESC NULLS LAST, ad_id
                        LIMIT :limit
                        """)
                .param("model", model)
                .param("limit", limit)
                .query((rs, rowNum) -> new PendingEmbedding(rs.getObject("ad_id", UUID.class), rs.getString("embedding_input")))
                .list();
    }

    @Override
    public boolean storeEmbedding(UUID adId, String input, float[] vector, String model, Instant at) {
        return jdbc.sql("""
                        UPDATE ad_documents SET embedding = CAST(:vector AS vector), embedding_model = :model,
                                                embedded_at = :at
                        WHERE ad_id = :adId AND embedding_input = :input
                        """)
                .param("vector", Vectors.literal(vector))
                .param("model", model)
                .param("at", Timestamp.from(at))
                .param("adId", adId)
                .param("input", input)
                .update() == 1;
    }

    @Override
    public int purgeTombstones(Instant before) {
        return jdbc.sql("DELETE FROM ad_documents WHERE NOT live AND source_event_at < :before")
                .param("before", Timestamp.from(before))
                .update();
    }
}
