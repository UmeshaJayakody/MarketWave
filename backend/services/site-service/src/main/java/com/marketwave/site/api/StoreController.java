package com.marketwave.site.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.site.application.StoreMediaService;
import com.marketwave.site.application.StoreService;
import com.marketwave.site.application.StoreViews.HandleCheck;
import com.marketwave.site.application.StoreViews.MyStore;
import com.marketwave.site.application.StoreViews.OpeningHours;
import com.marketwave.site.application.StoreViews.Social;
import com.marketwave.site.application.StoreViews.StoreCard;
import com.marketwave.site.application.StoreViews.StoreDetails;
import com.marketwave.site.application.StoreViews.UploadTicket;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/stores")
@Tag(name = "Stores")
public class StoreController {

    private final StoreService stores;
    private final StoreMediaService media;

    public StoreController(StoreService stores, StoreMediaService media) {
        this.stores = stores;
        this.media = media;
    }

    public record CreateRequest(@NotBlank @Size(min = 2, max = 80) String name, @NotBlank String handle,
                                @Size(min = 2, max = 2) String country, @Size(max = 100) String city,
                                @NotBlank @Size(max = 30) String phone, String templateId) {
    }

    public record ProfileRequest(@NotBlank @Size(min = 2, max = 80) String name, @Size(max = 140) String tagline,
                                 @Size(max = 2000) String description, @Size(max = 500) String logoUrl,
                                 @Size(max = 500) String coverUrl, @Size(max = 30) String phone,
                                 @Size(max = 30) String whatsapp, @Email @Size(max = 254) String email,
                                 @Size(max = 200) String address, @Size(max = 100) String city,
                                 @Size(min = 2, max = 2) String country,
                                 @DecimalMin("-90") @DecimalMax("90") Double latitude,
                                 @DecimalMin("-180") @DecimalMax("180") Double longitude,
                                 @Size(max = 7) List<OpeningHours> openingHours, Social social) {
    }

    public record UploadRequest(@NotBlank String contentType, @Positive long sizeBytes) {
    }

    @GetMapping
    @Operation(summary = "Dealer directory: active stores with a published website")
    ResponseEntity<List<StoreCard>> directory(@RequestParam(required = false) String q,
                                              @RequestParam(required = false) String city,
                                              @RequestParam(defaultValue = "60") int limit) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic())
                .body(stores.directory(q, city, limit));
    }

    @GetMapping("/handles/{handle}")
    @Operation(summary = "Is this web address free?")
    HandleCheck handle(@PathVariable String handle) {
        return stores.checkHandle(handle);
    }

    @PostMapping
    @Operation(summary = "Open a store", description = "Creates the store and drafts its website from a template.")
    ResponseEntity<StoreDetails> create(AuthenticatedUser user, @Valid @RequestBody CreateRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stores.create(user, new StoreService.CreateStore(
                body.name(), body.handle(), body.country(), body.city(), body.phone(), body.templateId())));
    }

    @GetMapping("/mine")
    @Operation(summary = "Stores I work on")
    List<MyStore> mine(AuthenticatedUser user) {
        return stores.mine(user.id());
    }

    @GetMapping("/{storeId}")
    @Operation(summary = "A store I work on, with my role")
    StoreDetails details(AuthenticatedUser user, @PathVariable UUID storeId) {
        return stores.details(user, storeId);
    }

    @PutMapping("/{storeId}")
    @Operation(summary = "Replace the store profile (needs owner or manager)")
    StoreDetails update(AuthenticatedUser user, @PathVariable UUID storeId, @Valid @RequestBody ProfileRequest body) {
        return stores.updateProfile(user, storeId, new StoreService.ProfileInput(body.name(), body.tagline(),
                body.description(), body.logoUrl(), body.coverUrl(), body.phone(), body.whatsapp(), body.email(),
                body.address(), body.city(), body.country(), body.latitude(), body.longitude(), body.openingHours(),
                body.social()));
    }

    @PostMapping("/{storeId}/media")
    @Operation(summary = "Upload URL for a store image", description = "PUT the file to uploadUrl with the given headers, then use publicUrl.")
    ResponseEntity<UploadTicket> upload(AuthenticatedUser user, @PathVariable UUID storeId,
                                        @Valid @RequestBody UploadRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(media.requestUpload(user, storeId, body.contentType(), body.sizeBytes()));
    }
}
