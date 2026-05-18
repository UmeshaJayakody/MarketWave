package org.motionstack.marketwave.authservice.service;

import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.authservice.dto.*;
import org.motionstack.marketwave.authservice.entity.User;
import org.motionstack.marketwave.authservice.entity.UserToken;
import org.motionstack.marketwave.authservice.exception.*;
import org.motionstack.marketwave.authservice.repository.UserRepository;
import org.motionstack.marketwave.authservice.repository.UserTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserRepository userRepo;
    private final UserTokenRepository tokenRepo;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redis;

    @Value("${jwt.refresh-token-expiry-ms}")
    private long refreshExpiryMs;

    private static final SecureRandom RANDOM = new SecureRandom();

    public AuthResponse register(RegisterRequest req) {
        if (userRepo.existsByEmail(req.getEmail().toLowerCase())) {
            throw new ConflictException("Email already registered");
        }
        User user = new User();
        user.setFirstName(req.getFirstName());
        user.setLastName(req.getLastName());
        user.setEmail(req.getEmail().toLowerCase());
        user.setPhone(req.getPhone());
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        user.setRole(req.getRole() != null ? req.getRole() : "BUYER");
        user.setCountry(req.getCountry());
        user = userRepo.save(user);

        // Send verification email
        String verifyToken = createToken(user, UserToken.Type.EMAIL_VERIFY, Duration.ofHours(24));
        emailService.sendVerificationEmail(user.getEmail(), verifyToken);

        return buildAuthResponse(user);
    }

    public AuthResponse login(LoginRequest req) {
        User user = userRepo.findByEmail(req.getEmail().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        if (!passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        return buildAuthResponse(user);
    }

    public AuthResponse refresh(String rawRefreshToken) {
        UserToken tokenEntity = tokenRepo.findByToken(rawRefreshToken)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (tokenEntity.getType() != UserToken.Type.REFRESH) {
            throw new UnauthorizedException("Invalid token type");
        }
        if (tokenEntity.isExpired()) {
            tokenRepo.delete(tokenEntity);
            throw new UnauthorizedException("Refresh token expired");
        }

        User user = tokenEntity.getUser();

        // Rotate: delete old refresh token and issue new one
        tokenRepo.delete(tokenEntity);

        return buildAuthResponse(user);
    }

    public void logout(String rawRefreshToken) {
        tokenRepo.findByToken(rawRefreshToken).ifPresent(tokenRepo::delete);
    }

    public void forgotPassword(String email) {
        userRepo.findByEmail(email.toLowerCase()).ifPresent(user -> {
            // Delete existing reset tokens
            tokenRepo.deleteByUserAndType(user, UserToken.Type.PASSWORD_RESET);
            String token = createToken(user, UserToken.Type.PASSWORD_RESET, Duration.ofHours(1));
            emailService.sendPasswordResetEmail(user.getEmail(), token);
        });
        // Always return success to prevent email enumeration
    }

    public void resetPassword(ResetPasswordRequest req) {
        UserToken tokenEntity = tokenRepo.findByToken(req.getToken())
                .orElseThrow(() -> new BadRequestException("Invalid or expired reset token"));

        if (tokenEntity.getType() != UserToken.Type.PASSWORD_RESET) {
            throw new BadRequestException("Invalid token type");
        }
        if (tokenEntity.isExpired()) {
            tokenRepo.delete(tokenEntity);
            throw new BadRequestException("Reset token has expired");
        }

        User user = tokenEntity.getUser();
        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        userRepo.save(user);

        // Invalidate all refresh tokens for this user
        tokenRepo.deleteByUser(user);
        tokenRepo.delete(tokenEntity);
    }

    public void verifyEmail(String token) {
        UserToken tokenEntity = tokenRepo.findByToken(token)
                .orElseThrow(() -> new BadRequestException("Invalid verification token"));

        if (tokenEntity.getType() != UserToken.Type.EMAIL_VERIFY) {
            throw new BadRequestException("Invalid token type");
        }
        if (tokenEntity.isExpired()) {
            tokenRepo.delete(tokenEntity);
            throw new BadRequestException("Verification token has expired");
        }

        User user = tokenEntity.getUser();
        user.setEmailVerified(true);
        userRepo.save(user);
        tokenRepo.delete(tokenEntity);
    }

    public User getUser(UUID id) {
        return userRepo.findById(id)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    public User updateProfile(UUID id, UpdateProfileRequest req) {
        User user = getUser(id);
        if (req.getFirstName() != null) user.setFirstName(req.getFirstName());
        if (req.getLastName() != null) user.setLastName(req.getLastName());
        if (req.getPhone() != null) user.setPhone(req.getPhone());
        if (req.getCountry() != null) user.setCountry(req.getCountry());
        if (req.getCity() != null) user.setCity(req.getCity());
        if (req.getAddress() != null) user.setAddress(req.getAddress());
        if (req.getAvatarUrl() != null) user.setAvatarUrl(req.getAvatarUrl());
        return userRepo.save(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshTokenValue = createToken(user, UserToken.Type.REFRESH,
                Duration.ofMillis(refreshExpiryMs));
        return new AuthResponse(accessToken, refreshTokenValue, UserResponse.from(user));
    }

    private String createToken(User user, UserToken.Type type, Duration ttl) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        UserToken t = new UserToken();
        t.setUser(user);
        t.setToken(raw);
        t.setType(type);
        t.setExpiresAt(Instant.now().plus(ttl));
        tokenRepo.save(t);
        return raw;
    }

    @Scheduled(cron = "0 0 3 * * *") // 3 AM daily
    public void purgeExpiredTokens() {
        tokenRepo.deleteExpiredTokens(Instant.now());
    }
}
