package com.marketwave.site.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.site.application.StoreViews.UploadTicket;
import com.marketwave.site.application.port.StoreMediaUploads;
import com.marketwave.site.domain.StoreRole.Permission;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/**
 * Store images (logo, banners, gallery, team photos) go straight from the browser to object
 * storage. They are shown as uploaded, so they are limited in type and size up front.
 */
@Service
public class StoreMediaService {

    public static final long MAX_BYTES = 8 * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");
    private static final Duration VALID_FOR = Duration.ofMinutes(10);

    private final StoreAccess access;
    private final StoreMediaUploads uploads;

    public StoreMediaService(StoreAccess access, StoreMediaUploads uploads) {
        this.access = access;
        this.uploads = uploads;
    }

    public UploadTicket requestUpload(AuthenticatedUser user, UUID storeId, String contentType, long sizeBytes) {
        access.require(storeId, user.id(), Permission.EDIT_SITE);
        return ticket("stores/" + storeId + "/", contentType, sizeBytes);
    }

    /** A cover photo for a guide; only staff reach this (checked by the controller). */
    public UploadTicket requestGuideCover(String contentType, long sizeBytes) {
        return ticket("guides/", contentType, sizeBytes);
    }

    private UploadTicket ticket(String folder, String contentType, long sizeBytes) {
        String extension = contentType == null ? null : EXTENSIONS.get(contentType.toLowerCase());
        if (extension == null) {
            throw new BadRequestException("UNSUPPORTED_IMAGE", "Use JPEG, PNG or WebP images");
        }
        if (sizeBytes <= 0 || sizeBytes > MAX_BYTES) {
            throw new BadRequestException("IMAGE_TOO_LARGE", "Images must be 8 MB or smaller");
        }
        String key = folder + UuidV7.generate() + "." + extension;
        StoreMediaUploads.Presigned presigned = uploads.presign(key, contentType.toLowerCase(), VALID_FOR);
        return new UploadTicket(presigned.url(), presigned.headers(), uploads.publicUrl(key), presigned.expiresAt());
    }
}
