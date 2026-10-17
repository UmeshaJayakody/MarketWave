package com.marketwave.station.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.station.application.port.StationMediaUploads;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Station photos (logo, cover, gallery, offers) go straight from the browser to object storage,
 * under the owner's folder. They are shown as uploaded, so type and size are limited up front.
 */
@Service
public class StationMediaService {

    public static final long MAX_BYTES = 8 * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");
    private static final Duration VALID_FOR = Duration.ofMinutes(10);

    public record UploadTicket(String uploadUrl, Map<String, String> headers, String publicUrl, Instant expiresAt) {
    }

    private final StationMediaUploads uploads;

    public StationMediaService(StationMediaUploads uploads) {
        this.uploads = uploads;
    }

    public UploadTicket requestUpload(AuthenticatedUser owner, String contentType, long sizeBytes) {
        String extension = contentType == null ? null : EXTENSIONS.get(contentType.toLowerCase());
        if (extension == null) {
            throw new BadRequestException("UNSUPPORTED_IMAGE", "Use JPEG, PNG or WebP images");
        }
        if (sizeBytes <= 0 || sizeBytes > MAX_BYTES) {
            throw new BadRequestException("IMAGE_TOO_LARGE", "Images must be 8 MB or smaller");
        }
        String key = "stations/" + owner.id() + "/" + UuidV7.generate() + "." + extension;
        StationMediaUploads.Presigned presigned = uploads.presign(key, contentType.toLowerCase(), VALID_FOR);
        return new UploadTicket(presigned.url(), presigned.headers(), uploads.publicUrl(key), presigned.expiresAt());
    }
}
