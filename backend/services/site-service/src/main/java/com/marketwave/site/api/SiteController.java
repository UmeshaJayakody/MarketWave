package com.marketwave.site.api;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.site.application.SiteService;
import com.marketwave.site.application.StoreViews.DraftView;
import com.marketwave.site.application.StoreViews.VersionView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.UUID;

/** A store's website as its editors see it. Every response carries the draft version as an ETag. */
@RestController
@RequestMapping("/api/v1/stores/{storeId}/site")
@Tag(name = "Site editor")
public class SiteController {

    private final SiteService sites;

    public SiteController(SiteService sites) {
        this.sites = sites;
    }

    public record PublishRequest(@Size(max = 140) String note) {
    }

    public record TemplateRequest(@NotBlank String templateId) {
    }

    @GetMapping
    @Operation(summary = "The draft, its version and what is live")
    ResponseEntity<DraftView> draft(AuthenticatedUser user, @PathVariable UUID storeId) {
        return tagged(sites.draft(user, storeId));
    }

    @PutMapping
    @Operation(summary = "Autosave the draft", description = "Send If-Match with the version you loaded; 409 if someone saved since.")
    ResponseEntity<DraftView> save(AuthenticatedUser user, @PathVariable UUID storeId,
                                   @RequestHeader(HttpHeaders.IF_MATCH) String ifMatch, @RequestBody JsonNode document) {
        return tagged(sites.saveDraft(user, storeId, document, version(ifMatch)));
    }

    @PostMapping("/publish")
    @Operation(summary = "Publish the draft as a new version (owner or manager)")
    ResponseEntity<DraftView> publish(AuthenticatedUser user, @PathVariable UUID storeId,
                                      @Valid @RequestBody(required = false) PublishRequest body) {
        return tagged(sites.publish(user, storeId, body == null ? null : body.note()));
    }

    @GetMapping("/versions")
    @Operation(summary = "Published versions, newest first")
    List<VersionView> versions(AuthenticatedUser user, @PathVariable UUID storeId) {
        return sites.versions(user, storeId);
    }

    @PostMapping("/versions/{versionId}/restore")
    @Operation(summary = "Roll back: publish an old version again as a new version")
    ResponseEntity<DraftView> restore(AuthenticatedUser user, @PathVariable UUID storeId, @PathVariable UUID versionId) {
        return tagged(sites.restore(user, storeId, versionId));
    }

    @PostMapping("/template")
    @Operation(summary = "Replace the draft with a starter template", description = "The live site is unchanged until you publish.")
    ResponseEntity<DraftView> applyTemplate(AuthenticatedUser user, @PathVariable UUID storeId,
                                            @RequestHeader(HttpHeaders.IF_MATCH) String ifMatch,
                                            @Valid @RequestBody TemplateRequest body) {
        return tagged(sites.applyTemplate(user, storeId, body.templateId(), version(ifMatch)));
    }

    private static ResponseEntity<DraftView> tagged(DraftView view) {
        return ResponseEntity.ok().eTag("\"" + view.version() + "\"").body(view);
    }

    private static long version(String ifMatch) {
        try {
            return Long.parseLong(ifMatch.replace("W/", "").replace("\"", "").strip());
        } catch (NumberFormatException e) {
            throw new BadRequestException("INVALID_IF_MATCH", "If-Match must be the version from the ETag, e.g. \"3\"");
        }
    }
}
