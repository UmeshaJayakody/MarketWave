package com.marketwave.identity.api.dto;

import com.marketwave.identity.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

/** Request bodies of the identity API. Validation errors become 400 problems listing each field. */
public final class AuthRequests {

    private AuthRequests() {
    }

    public record Register(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(max = 100) String firstName,
            @Size(max = 100) String lastName,
            @Size(max = 30) @Pattern(regexp = "^[+0-9 ()-]*$", message = "may contain only digits, spaces and + ( ) -") String phone,
            @NotBlank @Size(min = 2, max = 2) String country,
            @Size(max = 100) String city,
            boolean seller) {
    }

    public record Login(@NotBlank @Email String email, @NotBlank String password) {
    }

    /** {@code credential} is the ID token returned by Google Identity Services in the browser. */
    public record GoogleSignIn(@NotBlank String credential, @Size(min = 2, max = 2) String country) {
    }

    public record Token(@NotBlank String token) {
    }

    public record ForgotPassword(@NotBlank @Email String email) {
    }

    public record ResetPassword(@NotBlank String token, @NotBlank @Size(min = 8, max = 128) String newPassword) {
    }

    public record ChangePassword(@NotBlank String currentPassword,
                                 @NotBlank @Size(min = 8, max = 128) String newPassword) {
    }

    public record UpdateProfile(
            @NotBlank @Size(max = 100) String firstName,
            @Size(max = 100) String lastName,
            @Size(max = 30) @Pattern(regexp = "^[+0-9 ()-]*$", message = "may contain only digits, spaces and + ( ) -") String phone,
            @NotBlank @Size(min = 2, max = 2) String country,
            @Size(max = 100) String city,
            @Size(max = 500) @Pattern(regexp = "^(https://.*)?$", message = "must be an https URL") String avatarUrl) {
    }

    public record UpdateSettings(
            @NotBlank @Pattern(regexp = "en|si|ta") String language,
            @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
            @NotBlank @Pattern(regexp = "light|dark|system") String theme,
            boolean emailNotifications,
            boolean marketingEmails) {
    }

    public record Suspend(@NotBlank @Size(max = 500) String reason) {
    }

    public record ReplaceRoles(@NotEmpty Set<Role> roles) {
    }
}
