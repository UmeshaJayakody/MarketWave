package com.marketwave.site.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.site.application.GuideService;
import com.marketwave.site.application.GuideService.GuideView;
import com.marketwave.site.application.StoreMediaService;
import com.marketwave.site.application.StoreViews.UploadTicket;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Writing Reviews & guides: MarketWave staff (moderators and admins) only. */
@RestController
@RequestMapping("/api/v1/blog/admin/guides")
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
@Tag(name = "Reviews & guides (staff)")
public class GuideAdminController {

    private final GuideService guides;
    private final StoreMediaService media;

    public GuideAdminController(GuideService guides, StoreMediaService media) {
        this.guides = guides;
        this.media = media;
    }

    public record GuideRequest(@NotBlank @Size(min = 4, max = 160) String title, @Size(max = 300) String excerpt,
                               @NotBlank @Size(max = 40_000) String body, @Size(max = 500) String coverUrl,
                               @NotBlank String category, @Size(max = 60) String brandSlug, @Size(max = 80) String modelSlug,
                               @Size(max = 80) String byline, boolean featured, Long version) {
    }

    public record UploadRequest(@NotBlank String contentType, @Positive long sizeBytes) {
    }

    @GetMapping
    List<GuideView> list() {
        return guides.all();
    }

    @GetMapping("/{id}")
    GuideView get(@PathVariable UUID id) {
        return guides.get(id);
    }

    @PostMapping
    ResponseEntity<GuideView> create(AuthenticatedUser user, @Valid @RequestBody GuideRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(guides.create(user, input(body)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Save a guide", description = "Send the version you loaded; 409 if someone saved since.")
    GuideView update(@PathVariable UUID id, @Valid @RequestBody GuideRequest body) {
        return guides.update(id, input(body), version(body));
    }

    @PostMapping("/{id}/publish")
    GuideView publish(@PathVariable UUID id) {
        return guides.publish(id, true);
    }

    @PostMapping("/{id}/unpublish")
    GuideView unpublish(@PathVariable UUID id) {
        return guides.publish(id, false);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        guides.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/media")
    @Operation(summary = "Upload a cover photo", description = "PUT the file to uploadUrl with the given headers, then use publicUrl.")
    ResponseEntity<UploadTicket> media(@Valid @RequestBody UploadRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(media.requestGuideCover(body.contentType(), body.sizeBytes()));
    }

    private static long version(GuideRequest body) {
        return body.version() == null ? -1 : body.version();
    }

    private static GuideService.GuideInput input(GuideRequest body) {
        return new GuideService.GuideInput(body.title(), body.excerpt(), body.body(), body.coverUrl(), body.category(),
                body.brandSlug(), body.modelSlug(), body.byline(), body.featured());
    }
}
