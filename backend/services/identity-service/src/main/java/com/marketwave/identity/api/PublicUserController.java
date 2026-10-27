package com.marketwave.identity.api;

import com.marketwave.identity.application.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.UUID;

@RestController
@Tag(name = "Users")
public class PublicUserController {

    private final ProfileService profiles;

    public PublicUserController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/api/v1/users/{userId}/public-profile")
    @Operation(summary = "A seller's public profile (no contact details)")
    ResponseEntity<ProfileService.PublicProfile> publicProfile(@PathVariable UUID userId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .body(profiles.publicProfile(userId));
    }
}
