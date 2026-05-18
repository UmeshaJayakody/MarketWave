package org.motionstack.marketwave.authservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.authservice.dto.UpdateProfileRequest;
import org.motionstack.marketwave.authservice.dto.UserResponse;
import org.motionstack.marketwave.authservice.entity.User;
import org.motionstack.marketwave.authservice.service.AuthService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

    private final AuthService authService;

    @GetMapping
    public UserResponse getMe(Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        User user = authService.getUser(userId);
        return UserResponse.from(user);
    }

    @PutMapping
    public UserResponse updateMe(Authentication auth, @Valid @RequestBody UpdateProfileRequest req) {
        UUID userId = UUID.fromString(auth.getName());
        User user = authService.updateProfile(userId, req);
        return UserResponse.from(user);
    }
}
