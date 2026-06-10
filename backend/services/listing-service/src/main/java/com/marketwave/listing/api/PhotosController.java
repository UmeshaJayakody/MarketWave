package com.marketwave.listing.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.api.dto.ListingRequests;
import com.marketwave.listing.application.AdViews.PhotoView;
import com.marketwave.listing.application.MediaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Photo management: request an upload URL, upload directly to storage, then confirm. */
@RestController
@RequestMapping("/api/v1/ads/{adId}/photos")
@Tag(name = "Ad photos")
public class PhotosController {

    private final MediaService media;

    public PhotosController(MediaService media) {
        this.media = media;
    }

    @PostMapping
    @Operation(summary = "Get a presigned URL to upload one photo",
            description = "PUT the file to uploadUrl with the returned headers, then call /complete.")
    ResponseEntity<MediaService.UploadTicket> requestUpload(AuthenticatedUser user, @PathVariable UUID adId,
                                                            @Valid @RequestBody ListingRequests.RequestUpload body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(media.requestUpload(user, adId, body.view(), body.contentType(), body.sizeBytes()));
    }

    @PostMapping("/{photoId}/complete")
    @Operation(summary = "Confirm an upload; thumbnails are generated in the background")
    PhotoView complete(AuthenticatedUser user, @PathVariable UUID adId, @PathVariable UUID photoId) {
        return media.completeUpload(user, adId, photoId);
    }

    @PatchMapping("/{photoId}")
    @Operation(summary = "Change which side of the vehicle a photo shows")
    PhotoView changeView(AuthenticatedUser user, @PathVariable UUID adId, @PathVariable UUID photoId,
                         @Valid @RequestBody ListingRequests.ChangePhotoView body) {
        return media.changeView(user, adId, photoId, body.view());
    }

    @PutMapping("/order")
    @Operation(summary = "Reorder photos; the first is the cover")
    List<PhotoView> reorder(AuthenticatedUser user, @PathVariable UUID adId,
                            @Valid @RequestBody ListingRequests.ReorderPhotos body) {
        return media.reorder(user, adId, body.photoIds());
    }

    @DeleteMapping("/{photoId}")
    ResponseEntity<Void> delete(AuthenticatedUser user, @PathVariable UUID adId, @PathVariable UUID photoId) {
        media.delete(user, adId, photoId);
        return ResponseEntity.noContent().build();
    }
}
