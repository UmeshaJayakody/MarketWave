package com.marketwave.listing.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * One photo of an ad. The browser uploads the original straight to object storage; once
 * confirmed, thumbnails are generated in the background and the photo becomes READY.
 */
@Entity
@Table(name = "ad_media")
public class AdMedia extends BaseEntity {

    public static final Map<String, String> ALLOWED_TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ad_id", nullable = false, updatable = false)
    private VehicleAd ad;

    @Column(name = "object_key", nullable = false, updatable = false)
    private String objectKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "media_view", nullable = false)
    private MediaView view;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MediaStatus status;

    @Column(name = "width")
    private Integer width;

    @Column(name = "height")
    private Integer height;

    @Column(name = "thumb_key")
    private String thumbKey;

    @Column(name = "medium_key")
    private String mediumKey;

    @Column(name = "large_key")
    private String largeKey;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected AdMedia() {
    }

    private AdMedia(UUID id, VehicleAd ad, MediaView view, String contentType, long sizeBytes, int sortOrder) {
        super(id);
        this.ad = ad;
        this.view = view;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sortOrder = sortOrder;
        this.status = MediaStatus.PENDING_UPLOAD;
        this.objectKey = "ads/" + ad.getId() + "/" + id + "/original." + extensionFor(contentType);
    }

    static AdMedia pending(VehicleAd ad, MediaView view, String contentType, long sizeBytes, int sortOrder) {
        return new AdMedia(UuidV7.generate(), ad, view, contentType.toLowerCase(Locale.ROOT), sizeBytes, sortOrder);
    }

    public static String extensionFor(String contentType) {
        String extension = ALLOWED_TYPES.get(contentType == null ? "" : contentType.toLowerCase(Locale.ROOT));
        if (extension == null) {
            throw new BusinessRuleException("UNSUPPORTED_IMAGE_TYPE", "Upload JPEG, PNG or WebP photos");
        }
        return extension;
    }

    /** The file is in storage; thumbnails come next. */
    public void uploaded(long actualSizeBytes) {
        if (status != MediaStatus.PENDING_UPLOAD && status != MediaStatus.FAILED) {
            return;
        }
        this.sizeBytes = actualSizeBytes;
        this.status = MediaStatus.PROCESSING;
    }

    public void processed(int width, int height, String thumbKey, String mediumKey, String largeKey) {
        this.width = width;
        this.height = height;
        this.thumbKey = thumbKey;
        this.mediumKey = mediumKey;
        this.largeKey = largeKey;
        this.status = MediaStatus.READY;
    }

    public void failed() {
        this.status = MediaStatus.FAILED;
    }

    public void changeView(MediaView view) {
        this.view = view;
    }

    void moveTo(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public boolean isReady() {
        return status == MediaStatus.READY;
    }

    /** Object key prefix for this photo's files (original + variants). */
    public String keyPrefix() {
        return objectKey.substring(0, objectKey.lastIndexOf('/') + 1);
    }

    public VehicleAd getAd() { return ad; }
    public String getObjectKey() { return objectKey; }
    public MediaView getView() { return view; }
    public String getContentType() { return contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public MediaStatus getStatus() { return status; }
    public Integer getWidth() { return width; }
    public Integer getHeight() { return height; }
    public String getThumbKey() { return thumbKey; }
    public String getMediumKey() { return mediumKey; }
    public String getLargeKey() { return largeKey; }
    public int getSortOrder() { return sortOrder; }
}
