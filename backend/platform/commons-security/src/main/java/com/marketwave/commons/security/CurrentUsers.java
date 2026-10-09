package com.marketwave.commons.security;

import com.marketwave.commons.core.error.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Reads the current {@link AuthenticatedUser} from the security context. */
public final class CurrentUsers {

    private CurrentUsers() {
    }

    public static Optional<AuthenticatedUser> current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token && token.isAuthenticated()) {
            return Optional.of(fromJwt(token.getToken()));
        }
        return Optional.empty();
    }

    public static AuthenticatedUser require() {
        return current().orElseThrow(() -> new UnauthorizedException("Sign in to continue"));
    }

    public static AuthenticatedUser fromJwt(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return new AuthenticatedUser(
                UUID.fromString(jwt.getSubject()),
                jwt.getClaimAsString("email"),
                jwt.getClaimAsString("name"),
                roles == null ? new HashSet<>() : new HashSet<>(roles),
                Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")),
                jwt.hasClaim("site") ? UUID.fromString(jwt.getClaimAsString("site")) : null);
    }
}
