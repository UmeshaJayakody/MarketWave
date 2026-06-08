package com.marketwave.listing.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.application.AdViews.PhotoView;
import com.marketwave.listing.application.port.MediaStorage;
import com.marketwave.listing.domain.AdMedia;
import com.marketwave.listing.domain.AdStatus;
import com.marketwave.listing.domain.MediaView;
import com.marketwave.listing.domain.VehicleAd;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Photo uploads without proxying bytes through the service:
 * <ol>
 *   <li>{@link #requestUpload} records the photo and returns a short-lived presigned URL;</li>
 *   <li>the browser PUTs the file straight to object storage;</li>
 *   <li>{@link #completeUpload} confirms the object exists and is within limits, then
 *       thumbnails are generated in the background after commit.</li>
 * </ol>
 */
@Service
public class MediaService {

    /** Application events between the upload request and background processing. */
    public record PhotoUploaded(UUID photoId) {
    }

    public record PhotosDeleted(List<String> objectKeys) {
    }

    public record UploadTicket(PhotoView photo, String uploadUrl, Map<String, String> headers, Instant expiresAt) {
    }

    private final ListingCommands commands;
    private final MediaStorage storage;
    private final MediaProperties mediaProperties;
    private final ListingProperties listingProperties;
    private final ListingEvents events;
    private final ApplicationEventPublisher applicationEvents;

    public MediaService(ListingCommands commands, MediaStorage storage, MediaProperties mediaProperties,
                        ListingProperties listingProperties, ListingEvents events,
                        ApplicationEventPublisher applicationEvents) {
        this.commands = commands;
        this.storage = storage;
        this.mediaProperties = mediaProperties;
        this.listingProperties = listingProperties;
        this.events = events;
        this.applicationEvents = applicationEvents;
    }

    @Transactional
    public UploadTicket requestUpload(AuthenticatedUser user, UUID adId, MediaView view, String contentType, long sizeBytes) {
        checkSize(sizeBytes);
        VehicleAd ad = commands.loadOwned(user, adId);
        AdMedia photo = ad.addMedia(view, contentType, sizeBytes, listingProperties.maxPhotos());
        MediaStorage.PresignedUpload upload = storage.presignUpload(photo.getObjectKey(), photo.getContentType(),
                sizeBytes, mediaProperties.uploadUrlTtl());
        return new UploadTicket(AdViews.photo(photo, mediaProperties), upload.url(), upload.requiredHeaders(),
                upload.expiresAt());
    }

    @Transactional
    public PhotoView completeUpload(AuthenticatedUser user, UUID adId, UUID photoId) {
        VehicleAd ad = commands.loadOwned(user, adId);
        AdMedia photo = ad.media(photoId);
        MediaStorage.StoredObject stored = storage.stat(photo.getObjectKey())
                .orElseThrow(() -> new BadRequestException("UPLOAD_NOT_FOUND", "The file has not been uploaded yet"));
        if (stored.sizeBytes() > listingProperties.maxPhotoBytes()) {
            ad.removeMedia(photoId);
            applicationEvents.publishEvent(new PhotosDeleted(List.of(photo.getObjectKey())));
            throw new BusinessRuleException("PHOTO_TOO_LARGE", "Photos can be at most "
                    + listingProperties.maxPhotoBytes() / (1024 * 1024) + " MB");
        }
        photo.uploaded(stored.sizeBytes());
        applicationEvents.publishEvent(new PhotoUploaded(photoId));
        return AdViews.photo(photo, mediaProperties);
    }

    @Transactional
    public PhotoView changeView(AuthenticatedUser user, UUID adId, UUID photoId, MediaView view) {
        VehicleAd ad = commands.loadOwned(user, adId);
        AdMedia photo = ad.media(photoId);
        photo.changeView(view);
        return AdViews.photo(photo, mediaProperties);
    }

    @Transactional
    public List<PhotoView> reorder(AuthenticatedUser user, UUID adId, List<UUID> photoIds) {
        VehicleAd ad = commands.loadOwned(user, adId);
        ad.reorderMedia(photoIds);
        events.updatedIfLive(ad);
        return ad.getMedia().stream().map(photo -> AdViews.photo(photo, mediaProperties)).toList();
    }

    @Transactional
    public void delete(AuthenticatedUser user, UUID adId, UUID photoId) {
        VehicleAd ad = commands.loadOwned(user, adId);
        AdMedia photo = ad.media(photoId);
        if (ad.getStatus() == AdStatus.ACTIVE && photo.isReady() && ad.readyPhotoCount() == 1) {
            throw new BusinessRuleException("LAST_PHOTO", "A live ad needs at least one photo; add another before removing this one");
        }
        ad.removeMedia(photoId);
        applicationEvents.publishEvent(new PhotosDeleted(keysOf(photo)));
        events.updatedIfLive(ad);
    }

    private void checkSize(long sizeBytes) {
        if (sizeBytes <= 0 || sizeBytes > listingProperties.maxPhotoBytes()) {
            throw new BusinessRuleException("PHOTO_TOO_LARGE", "Photos can be at most "
                    + listingProperties.maxPhotoBytes() / (1024 * 1024) + " MB");
        }
    }

    static List<String> keysOf(AdMedia photo) {
        return java.util.stream.Stream.of(photo.getObjectKey(), photo.getThumbKey(), photo.getMediumKey(), photo.getLargeKey())
                .filter(java.util.Objects::nonNull)
                .toList();
    }
}
