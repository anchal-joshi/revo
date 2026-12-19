package com.revo.auth.service;

import com.revo.auth.AuthProperties;
import com.revo.auth.dto.AuthResponse;
import com.revo.auth.dto.SessionResult;
import com.revo.auth.dto.UserSummary;
import com.revo.auth.entity.RefreshToken;
import com.revo.auth.repository.RefreshTokenRepository;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ForbiddenException;
import com.revo.common.exception.UnauthorizedException;
import com.revo.common.util.SecureTokens;
import com.revo.security.JwtService;
import com.revo.user.entity.User;
import com.revo.user.entity.UserStatus;
import com.revo.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthSessionService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthProperties authProperties;
    private final LoginRateLimiter loginRateLimiter;

    /** A real BCrypt hash we compare against when the email is unknown, so timing doesn't reveal it. */
    private final String dummyPasswordHash;

    public AuthSessionService(UserRepository userRepository,
                              RefreshTokenRepository refreshTokenRepository,
                              PasswordEncoder passwordEncoder,
                              JwtService jwtService,
                              AuthProperties authProperties,
                              LoginRateLimiter loginRateLimiter) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authProperties = authProperties;
        this.loginRateLimiter = loginRateLimiter;
        this.dummyPasswordHash = passwordEncoder.encode("revo-dummy-password-for-timing");
    }

    @Transactional
    public SessionResult login(String rawEmail, String password, String clientIp) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);

        loginRateLimiter.checkAllowed(email, clientIp);

        Optional<User> found = userRepository.findByEmail(email);
        String hashToCheck = found.map(User::getPasswordHash).orElse(dummyPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(password, hashToCheck);

        if (found.isEmpty() || !passwordMatches) {
            loginRateLimiter.recordFailure(email, clientIp);
            throw new UnauthorizedException("Invalid email or password");
        }

        User user = found.get();
        if (!user.isEmailVerified()) {
            throw new ForbiddenException("Please verify your email before logging in");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("This account is not active");
        }

        loginRateLimiter.recordSuccess(email, clientIp);
        return issueSession(user);
    }

    /** Creates a new refresh token row and a fresh access token. Reused by refresh later. */
    SessionResult issueSession(User user) {
        String rawRefreshToken = SecureTokens.generate();
        refreshTokenRepository.save(new RefreshToken(
                user,
                SecureTokens.sha256(rawRefreshToken),
                Instant.now().plus(authProperties.refreshTokenExpirationDays(), ChronoUnit.DAYS)));

        AuthResponse response = new AuthResponse(
                jwtService.generateAccessToken(user),
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds(),
                new UserSummary(user.getId(), user.getFullName(), user.getEmail(),
                        user.getRole(), user.getProfileImageUrl()));

        return new SessionResult(response, rawRefreshToken);
    }

    /**
     * Rotation: every refresh revokes the presented token and issues a new one.
     * noRollbackFor matters: on reuse detection we revoke all sessions and THEN throw.
     * Without it, the exception would roll the revocation back.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public SessionResult refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new UnauthorizedException("Invalid refresh token");
        }

        RefreshToken token = refreshTokenRepository
                .findByTokenHashForUpdate(SecureTokens.sha256(rawToken.trim()))
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        User user = token.getUser();

        // An already-revoked token is being presented again: it was either stolen or replayed.
        if (token.getRevokedAt() != null) {
            revokeAllForUser(user.getId());
            throw new UnauthorizedException("Invalid refresh token");
        }
        if (!token.isUsable(Instant.now())) {
            throw new UnauthorizedException("Invalid refresh token");
        }

        token.revoke();

        if (!user.canLogin()) {
            throw new UnauthorizedException("Invalid refresh token");
        }
        return issueSession(user);
    }

    /** Idempotent: unknown or missing tokens are ignored. Only revokes tokens owned by the caller. */
    @Transactional
    public void logout(UUID userId, String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(SecureTokens.sha256(rawToken.trim()))
                .filter(t -> t.getUser().getId().equals(userId))
                .ifPresent(RefreshToken::revoke);
    }

    @Transactional(readOnly = true)
    public UserSummary getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));
        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(),
                user.getRole(), user.getProfileImageUrl());
    }

    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));

        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from the current password");
        }

        user.changePasswordHash(passwordEncoder.encode(newPassword));
        revokeAllForUser(userId);
    }

    private void revokeAllForUser(UUID userId) {
        refreshTokenRepository.findByUser_IdAndRevokedAtIsNull(userId)
                .forEach(RefreshToken::revoke);
    }


}