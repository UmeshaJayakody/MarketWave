package com.marketwave.rental.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.rental.application.HostService;
import com.marketwave.rental.application.RentalMediaService;
import com.marketwave.rental.application.RentalMediaService.UploadTicket;
import com.marketwave.rental.application.RentalViews.HostDirectory;
import com.marketwave.rental.application.RentalViews.HostPage;
import com.marketwave.rental.application.RentalViews.OwnedHost;
import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Owners' profiles: their own, to edit, and everyone's pages and directory. */
@RestController
@RequestMapping("/api/v1/rentals")
@Tag(name = "Rental owners")
public class RentalHostController {

    /** @param version on an edit, the version the owner started from (left out the first time) */
    public record HostRequest(String name, HostKind kind, String about, String logoUrl, String coverUrl, String phone,
                              String whatsapp, String email, String address, String city, double latitude,
                              double longitude, Long version) {
        Host.Profile toProfile() {
            return new Host.Profile(name, kind, about, logoUrl, coverUrl, phone, whatsapp, email, address, city, latitude,
                    longitude);
        }
    }

    public record UploadRequest(@NotBlank String contentType, long sizeBytes) {
    }

    private final HostService hosts;
    private final RentalMediaService media;

    public RentalHostController(HostService hosts, RentalMediaService media) {
        this.hosts = hosts;
        this.media = media;
    }

    @GetMapping("/owners")
    @Operation(summary = "Owners with a vehicle to rent, best rated first")
    HostDirectory directory(@RequestParam(required = false) String city, @RequestParam(defaultValue = "0") int page) {
        return hosts.directory(city, page);
    }

    @GetMapping("/owners/{slug}")
    @Operation(summary = "An owner's page: who they are, their vehicles and reviews")
    HostPage page(@PathVariable String slug) {
        return hosts.page(slug);
    }

    @GetMapping("/host")
    @Operation(summary = "Your rental profile (204 until you make one)")
    ResponseEntity<OwnedHost> mine(AuthenticatedUser user) {
        return hosts.mine(user).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/host")
    @Operation(summary = "Make your rental profile, or change it")
    OwnedHost save(AuthenticatedUser user, @Valid @RequestBody HostRequest body) {
        return hosts.save(user, body.toProfile(), body.version());
    }

    @PostMapping("/media")
    @Operation(summary = "Upload a photo", description = "PUT the file to uploadUrl, then use publicUrl.")
    UploadTicket upload(AuthenticatedUser owner, @Valid @RequestBody UploadRequest body) {
        return media.requestUpload(owner, body.contentType(), body.sizeBytes());
    }
}
