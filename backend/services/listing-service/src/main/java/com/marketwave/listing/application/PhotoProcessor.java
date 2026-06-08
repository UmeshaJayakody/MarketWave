package com.marketwave.listing.application;

import com.marketwave.listing.application.port.ImageResizer;
import com.marketwave.listing.application.port.ImageResizer.Variant;
import com.marketwave.listing.application.port.MediaStorage;
import com.marketwave.listing.domain.AdMedia;
import com.marketwave.listing.domain.AdMediaRepository;
import com.marketwave.listing.domain.MediaStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

/**
 * Generates photo sizes after the upload is confirmed. Runs after commit on its own
 * virtual thread; slow image work never holds a database transaction open, and a
 * sweeper job retries photos stuck in PROCESSING (e.g. the instance restarted mid-way).
 */
@Component
public class PhotoProcessor {

    private static final Logger log = LoggerFactory.getLogger(PhotoProcessor.class);

    private final AdMediaRepository photos;
    private final MediaStorage storage;
    private final ImageResizer resizer;
    private final ListingEvents events;
    private final TransactionTemplate transactions;

    public PhotoProcessor(AdMediaRepository photos, MediaStorage storage, ImageResizer resizer, ListingEvents events,
                          TransactionTemplate transactions) {
        this.photos = photos;
        this.storage = storage;
        this.resizer = resizer;
        this.events = events;
        this.transactions = transactions;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUploaded(MediaService.PhotoUploaded event) {
        process(event.photoId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDeleted(MediaService.PhotosDeleted event) {
        try {
            storage.delete(event.objectKeys());
        } catch (RuntimeException e) {
            log.warn("Could not delete {} photo objects: {}", event.objectKeys().size(), e.getMessage());
        }
    }

    public void process(UUID photoId) {
        AdMedia photo = photos.findById(photoId).orElse(null);
        if (photo == null || photo.getStatus() != MediaStatus.PROCESSING) {
            return;
        }
        String prefix = photo.keyPrefix();
        ImageResizer.Resized resized;
        try {
            resized = resizer.resize(storage.read(photo.getObjectKey()));
            for (var variant : resized.variants().entrySet()) {
                storage.write(prefix + variant.getKey().name().toLowerCase() + ".jpg", variant.getValue(), "image/jpeg");
            }
        } catch (RuntimeException e) {
            log.warn("Photo {} could not be processed: {}", photoId, e.getMessage());
            transactions.executeWithoutResult(status -> photos.findById(photoId).ifPresent(AdMedia::failed));
            return;
        }
        transactions.executeWithoutResult(status -> photos.findById(photoId).ifPresent(current -> {
            current.processed(resized.width(), resized.height(),
                    prefix + Variant.THUMB.name().toLowerCase() + ".jpg",
                    prefix + Variant.MEDIUM.name().toLowerCase() + ".jpg",
                    prefix + Variant.LARGE.name().toLowerCase() + ".jpg");
            events.updatedIfLive(current.getAd());
        }));
    }
}
