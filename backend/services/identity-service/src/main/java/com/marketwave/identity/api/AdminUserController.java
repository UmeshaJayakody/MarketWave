package com.marketwave.identity.api;

import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.identity.api.dto.AuthRequests;
import com.marketwave.identity.application.AdminUserService;
import com.marketwave.identity.application.UserView;
import com.marketwave.identity.domain.Role;
import com.marketwave.identity.domain.UserStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** User management for moderators; changing roles is reserved for admins. */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
@Validated
@Tag(name = "Admin: users")
public class AdminUserController {

    private final AdminUserService admin;

    public AdminUserController(AdminUserService admin) {
        this.admin = admin;
    }

    @GetMapping
    @Operation(summary = "Search users", description = "Newest first, keyset-paginated with an opaque cursor.")
    CursorPage<UserView> search(@RequestParam(required = false) String q,
                                @RequestParam(required = false) UserStatus status,
                                @RequestParam(required = false) Role role,
                                @RequestParam(required = false) String cursor,
                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return admin.search(new AdminUserService.UserSearch(q, status, role), cursor, limit);
    }

    @GetMapping("/{userId}")
    UserView get(@PathVariable UUID userId) {
        return admin.get(userId);
    }

    @PostMapping("/{userId}/suspend")
    @Operation(summary = "Suspend a user", description = "Ends all their sessions and hides their content.")
    UserView suspend(AuthenticatedUser actor, @PathVariable UUID userId, @Valid @RequestBody AuthRequests.Suspend body) {
        return admin.suspend(actor.id(), userId, body.reason());
    }

    @PostMapping("/{userId}/reactivate")
    UserView reactivate(AuthenticatedUser actor, @PathVariable UUID userId) {
        return admin.reactivate(actor.id(), userId);
    }

    @PutMapping("/{userId}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Replace a user's roles (admins only)")
    UserView replaceRoles(AuthenticatedUser actor, @PathVariable UUID userId,
                          @Valid @RequestBody AuthRequests.ReplaceRoles body) {
        return admin.replaceRoles(actor.id(), userId, body.roles());
    }
}
