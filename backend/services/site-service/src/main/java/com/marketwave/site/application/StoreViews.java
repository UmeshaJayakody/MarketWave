package com.marketwave.site.application;

import com.marketwave.site.domain.StoreRole;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Response shapes of the store, site and blog APIs. */
public final class StoreViews {

    private StoreViews() {
    }

    public record OpeningHours(String day, String open, String close) {
    }

    public record Social(String facebook, String instagram, String youtube, String tiktok) {
    }

    /** What visitors see of a store (its website header, footer, contact block). */
    public record PublicStore(UUID id, String handle, String name, String tagline, String description, String logoUrl,
                              String coverUrl, String phone, String whatsapp, String email, String address, String city,
                              String country, Double latitude, Double longitude, List<OpeningHours> openingHours,
                              Social social) {
    }

    /** A store in the dealer directory: its cover photo heads the card. */
    public record StoreCard(UUID id, String handle, String name, String tagline, String logoUrl, String coverUrl,
                            String city, String country) {
    }

    /** A store the signed-in user works on, for their dashboard. */
    public record MyStore(UUID id, String handle, String name, String logoUrl, StoreRole role, boolean published,
                          Instant publishedAt) {
    }

    public record StoreDetails(PublicStore store, StoreRole role, String status, boolean published, Instant publishedAt) {
    }

    public record HandleCheck(String handle, boolean available, String reason) {
    }

    /** The editor's view of a site: the draft, its version for If-Match, and what is live. */
    public record DraftView(UUID storeId, String handle, JsonNode document, long version, Integer publishedVersion,
                            Instant publishedAt) {
    }

    public record VersionView(UUID id, int number, String note, Instant publishedAt, UUID publishedBy, boolean live) {
    }

    /** A live website as the renderer needs it. {@code document} is null until the first publish. */
    public record PublishedSite(PublicStore store, JsonNode document, Integer version, Instant publishedAt) {
    }

    /**
     * What identity-service and notification-service need to serve a dealer's customers: whose
     * site it is, how its emails look, and whether customers can sign up and sign in there.
     */
    public record SiteAccounts(UUID storeId, String handle, String name, String logoUrl, String email, String primary,
                               boolean open, String signOff) {
    }

    public record TemplateView(String id, String name, String description, String primary, String accent, String mode,
                               String font) {
    }

    public record BlogPostView(UUID id, String slug, String title, String excerpt, String body, String coverUrl,
                               String status, Instant publishedAt, Instant updatedAt, long version) {
    }

    public record BlogPostSummary(String slug, String title, String excerpt, String coverUrl, Instant publishedAt) {
    }

    public record UploadTicket(String uploadUrl, Map<String, String> headers, String publicUrl,
                               Instant expiresAt) {
    }
}
