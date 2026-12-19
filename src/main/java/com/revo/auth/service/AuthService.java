package com.revo.auth.service;

import com.revo.auth.AuthProperties;
import com.revo.auth.dto.RegisterRequest;
import com.revo.auth.dto.RegisterResponse;
import com.revo.auth.entity.EmailVerificationToken;
import com.revo.auth.event.VerificationEmailRequestedEvent;
import com.revo.auth.repository.EmailVerificationTokenRepository;
import com.revo.category.entity.Category;
import com.revo.category.repository.CategoryRepository;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.util.SecureTokens;
import com.revo.user.entity.CustomInterest;
import com.revo.user.entity.User;
import com.revo.user.entity.UserInterest;
import com.revo.user.entity.UserStatus;
import com.revo.user.repository.CustomInterestRepository;
import com.revo.user.repository.UserInterestRepository;
import com.revo.user.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    private final ResendVerificationRateLimiter resendRateLimiter;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final UserInterestRepository userInterestRepository;
    private final CustomInterestRepository customInterestRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties authProperties;
    private final ApplicationEventPublisher eventPublisher;

    public AuthService(UserRepository userRepository,
                       CategoryRepository categoryRepository,
                       UserInterestRepository userInterestRepository,
                       CustomInterestRepository customInterestRepository,
                       EmailVerificationTokenRepository tokenRepository,
                       PasswordEncoder passwordEncoder,
                       AuthProperties authProperties,
                       ApplicationEventPublisher eventPublisher,
                       ResendVerificationRateLimiter resendRateLimiter) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.userInterestRepository = userInterestRepository;
        this.customInterestRepository = customInterestRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authProperties = authProperties;
        this.eventPublisher = eventPublisher;
        this.resendRateLimiter = resendRateLimiter;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("An account with this email already exists");
        }

        if (userRepository.existsByDeletedEmailHash(SecureTokens.sha256(email))) {
            throw new ConflictException("An account with this email already exists");
        }

        List<Category> categories = resolveCategories(request.interestCategoryIds());
        List<String> customNames = normalizeCustomInterests(request.customInterests());

        User user = userRepository.save(new User(
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                request.phone().trim(),
                request.district().trim(),
                request.municipality().trim(),
                blankToNull(request.bio())));

        userInterestRepository.saveAll(
                categories.stream().map(c -> new UserInterest(user, c)).toList());
        customInterestRepository.saveAll(
                customNames.stream().map(n -> new CustomInterest(user, n)).toList());

        issueVerificationToken(user);

        return new RegisterResponse(user.getId(), user.getEmail(), user.isEmailVerified());
    }

    private List<Category> resolveCategories(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<UUID> distinctIds = Set.copyOf(ids);
        List<Category> found = categoryRepository.findAllByIdInAndActiveTrue(distinctIds);
        if (found.size() != distinctIds.size()) {
            throw new BadRequestException("One or more selected interest categories are invalid");
        }
        return found;
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        EmailVerificationToken token = tokenRepository
                .findByTokenHash(SecureTokens.sha256(rawToken.trim()))
                .filter(t -> t.isUsable(Instant.now()))
                .orElseThrow(() -> new BadRequestException("Invalid or expired verification token"));

        User user = token.getUser();
        if (user.getStatus() == UserStatus.DELETED) {
            throw new BadRequestException("Invalid or expired verification token");
        }

        token.markUsed();
        if (!user.isEmailVerified()) {
            user.markEmailVerified();
        }
        // Any other outstanding links for this user are now useless
        tokenRepository.findByUser_IdAndUsedAtIsNull(user.getId())
                .forEach(EmailVerificationToken::markUsed);
    }

    /** Always completes silently, whether or not the email exists, so callers can't probe for accounts. */
    @Transactional
    public void resendVerification(String rawEmail, String clientIp) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        resendRateLimiter.check(email, clientIp);

        userRepository.findByEmail(email)
                .filter(u -> !u.isEmailVerified() && u.getStatus() == UserStatus.ACTIVE)
                .ifPresent(this::issueVerificationToken);
    }

    private void issueVerificationToken(User user) {
        // Only the newest link should work
        tokenRepository.findByUser_IdAndUsedAtIsNull(user.getId())
                .forEach(EmailVerificationToken::markUsed);

        String rawToken = SecureTokens.generate();
        long hours = authProperties.emailVerificationExpirationHours();
        tokenRepository.save(new EmailVerificationToken(
                user,
                SecureTokens.sha256(rawToken),
                Instant.now().plus(hours, ChronoUnit.HOURS)));

        eventPublisher.publishEvent(new VerificationEmailRequestedEvent(
                user.getEmail(), user.getFullName(), rawToken, hours));
    }

    /** Trims, drops blanks and removes case-insensitive duplicates, keeping the first spelling. */
    private List<String> normalizeCustomInterests(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String name : raw) {
            String trimmed = name.trim();
            if (!trimmed.isEmpty()) {
                unique.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}