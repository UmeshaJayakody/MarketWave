package com.marketwave.identity.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.identity.api.dto.AuthRequests;
import com.marketwave.identity.application.ProfileService;
import com.marketwave.identity.application.UserView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's own profile and settings. */
@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "My account")
public class MeController {

    private final ProfileService profiles;

    public MeController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping
    @Operation(summary = "My profile and settings")
    UserView me(AuthenticatedUser user) {
        return profiles.get(user.id());
    }

    @PatchMapping
    @Operation(summary = "Update my profile")
    UserView updateProfile(AuthenticatedUser user, @Valid @RequestBody AuthRequests.UpdateProfile body) {
        return profiles.updateProfile(user.id(), new ProfileService.UpdateProfileCommand(body.firstName(),
                body.lastName(), body.phone(), body.country(), body.city(), body.avatarUrl()));
    }

    @PutMapping("/settings")
    @Operation(summary = "Replace my settings")
    UserView updateSettings(AuthenticatedUser user, @Valid @RequestBody AuthRequests.UpdateSettings body) {
        return profiles.updateSettings(user.id(), new ProfileService.UpdateSettingsCommand(body.language(),
                body.currency(), body.theme(), body.emailNotifications(), body.marketingEmails()));
    }

    @PostMapping("/seller")
    @Operation(summary = "Start selling", description = "Adds the SELLER role; refresh the access token afterwards.")
    UserView becomeSeller(AuthenticatedUser user) {
        return profiles.becomeSeller(user.id());
    }
}
