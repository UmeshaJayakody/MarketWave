package com.marketwave.identity.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.identity.api.dto.AuthRequests;
import com.marketwave.identity.api.dto.AuthResponse;
import com.marketwave.identity.application.AuthResult;
import com.marketwave.identity.application.AuthenticationService;
import com.marketwave.identity.application.ClientInfo;
import com.marketwave.identity.application.EmailVerificationService;
import com.marketwave.identity.application.GoogleSignInService;
import com.marketwave.identity.application.PasswordService;
import com.marketwave.identity.application.RegistrationService;
import com.marketwave.identity.application.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Sign-up, sign-in and session endpoints. Everything that reads the refresh cookie lives
 * under {@code /api/v1/auth}, because the cookie's path limits it to these URLs.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Accounts, sign-in, sessions and password management")
public class AuthController {

    private final RegistrationService registration;
    private final AuthenticationService authentication;
    private final GoogleSignInService googleSignIn;
    private final SessionService sessions;
    private final EmailVerificationService emailVerification;
    private final PasswordService passwords;
    private final RefreshCookies cookies;

    public AuthController(RegistrationService registration, AuthenticationService authentication,
                          GoogleSignInService googleSignIn, SessionService sessions,
                          EmailVerificationService emailVerification, PasswordService passwords,
                          RefreshCookies cookies) {
        this.registration = registration;
        this.authentication = authentication;
        this.googleSignIn = googleSignIn;
        this.sessions = sessions;
        this.emailVerification = emailVerification;
        this.passwords = passwords;
        this.cookies = cookies;
    }

    @PostMapping("/register")
    @Operation(summary = "Create an account and sign in", description = "Sends a verification email.")
    ResponseEntity<AuthResponse> register(@Valid @RequestBody AuthRequests.Register body, HttpServletRequest request) {
        AuthResult result = registration.register(new RegistrationService.RegisterCommand(body.email(), body.password(),
                body.firstName(), body.lastName(), body.phone(), body.country(), body.city(), body.seller()),
                client(request));
        return withSession(HttpStatus.CREATED, result);
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with email and password")
    ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequests.Login body, HttpServletRequest request) {
        return withSession(HttpStatus.OK, authentication.login(body.email(), body.password(), client(request)));
    }

    @PostMapping("/google")
    @Operation(summary = "Sign in with a Google ID token", description = "Creates or links the account as needed.")
    ResponseEntity<AuthResponse> google(@Valid @RequestBody AuthRequests.GoogleSignIn body, HttpServletRequest request) {
        return withSession(HttpStatus.OK, googleSignIn.signIn(body.credential(), body.country(), client(request)));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Exchange the refresh cookie for a new access token", description = "Rotates the refresh token.")
    ResponseEntity<AuthResponse> refresh(HttpServletRequest request) {
        AuthResult result = sessions.refresh(cookies.read(request).orElse(null), client(request));
        return withSession(HttpStatus.OK, result);
    }

    @PostMapping("/logout")
    @Operation(summary = "Sign out of this device")
    ResponseEntity<Void> logout(HttpServletRequest request) {
        sessions.endSession(cookies.read(request).orElse(null));
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear().toString()).build();
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Confirm an email address with the token from the email link")
    ResponseEntity<Void> verifyEmail(@Valid @RequestBody AuthRequests.Token body) {
        emailVerification.verify(body.token());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verify-email/resend")
    @Operation(summary = "Send the verification email again")
    ResponseEntity<Void> resendVerification(AuthenticatedUser user) {
        emailVerification.resend(user.id());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Email a password reset link", description = "Always 202, whether or not the email exists.")
    ResponseEntity<Void> forgotPassword(@Valid @RequestBody AuthRequests.ForgotPassword body) {
        passwords.requestReset(body.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Set a new password with the token from the reset email", description = "Signs out every device.")
    ResponseEntity<Void> resetPassword(@Valid @RequestBody AuthRequests.ResetPassword body) {
        passwords.resetPassword(body.token(), body.newPassword());
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear().toString()).build();
    }

    @PostMapping("/password")
    @Operation(summary = "Change password while signed in", description = "Other devices are signed out.")
    ResponseEntity<Void> changePassword(AuthenticatedUser user, @Valid @RequestBody AuthRequests.ChangePassword body,
                                        HttpServletRequest request) {
        passwords.changePassword(user.id(), body.currentPassword(), body.newPassword(),
                cookies.read(request).orElse(null));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sessions")
    @Operation(summary = "List devices currently signed in")
    List<SessionService.SessionView> sessions(AuthenticatedUser user, HttpServletRequest request) {
        return sessions.activeSessions(user.id(), cookies.read(request).orElse(null));
    }

    @DeleteMapping("/sessions/{sessionId}")
    @Operation(summary = "Sign out a specific device")
    ResponseEntity<Void> endSession(AuthenticatedUser user, @PathVariable UUID sessionId) {
        sessions.endSession(user.id(), sessionId);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<AuthResponse> withSession(HttpStatus status, AuthResult result) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookies.issue(result.refreshToken(), result.refreshExpiresAt()).toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(AuthResponse.of(result));
    }

    private static ClientInfo client(HttpServletRequest request) {
        return new ClientInfo(request.getHeader(HttpHeaders.USER_AGENT), request.getRemoteAddr());
    }
}
