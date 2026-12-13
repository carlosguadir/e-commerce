package com.blossom.shop.auth;

import com.blossom.shop.auth.dto.ChangePasswordRequest;
import com.blossom.shop.auth.dto.LoginRequest;
import com.blossom.shop.auth.dto.RegisterRequest;
import com.blossom.shop.auth.dto.UserResponse;
import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import com.blossom.shop.shared.security.AuditLog;
import com.blossom.shop.user.Role;
import com.blossom.shop.user.User;
import com.blossom.shop.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final RefreshTokenService refreshTokenService;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final PrivacyProperties privacyProperties;
    private final Clock clock;
    private final String dummyPasswordHash;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenService refreshTokenService,
            JwtService jwtService,
            PasswordEncoder passwordEncoder,
            PrivacyProperties privacyProperties,
            Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenService = refreshTokenService;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.privacyProperties = privacyProperties;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional
    public AuthResult register(RegisterRequest request) {
        if (privacyProperties.requireConsent() && !Boolean.TRUE.equals(request.acceptedPrivacyPolicy())) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "Privacy policy acceptance is required");
        }

        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS, "Email is already registered");
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        user.setMustChangePassword(false);
        user.setFailedLoginAttempts(0);
        if (Boolean.TRUE.equals(request.acceptedPrivacyPolicy())) {
            user.setPrivacyConsentAt(Instant.now(clock));
        }
        userRepository.save(user);

        return issueTokens(user);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult login(LoginRequest request) {
        Instant now = Instant.now(clock);
        User user = userRepository.findByEmailIgnoreCase(normalizeEmail(request.email())).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            logLoginFailure(null, "unknown_user", false);
            throw invalidCredentials();
        }

        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            logLoginFailure(user.getId(), "account_locked", false);
            throw invalidCredentials();
        }
        if (user.getLockedUntil() != null) {
            user.setLockedUntil(null);
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            boolean lockTriggered = attempts >= MAX_FAILED_ATTEMPTS;
            user.setFailedLoginAttempts(attempts);
            if (lockTriggered) {
                user.setFailedLoginAttempts(0);
                user.setLockedUntil(now.plus(LOCK_DURATION));
            }
            userRepository.save(user);
            logLoginFailure(user.getId(), "bad_password", lockTriggered);
            throw invalidCredentials();
        }

        if (user.getFailedLoginAttempts() != 0 || user.getLockedUntil() != null) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            userRepository.save(user);
        }

        return issueTokens(user);
    }

    public AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN, "Invalid refresh token");
        }
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawRefreshToken);
        return new AuthResult(
                jwtService.createAccessToken(rotation.user()),
                rotation.rawToken(),
                jwtService.accessTokenTtlSeconds(),
                UserResponse.from(rotation.user()));
    }

    public void logout(String rawRefreshToken) {
        refreshTokenService.revokeByToken(rawRefreshToken);
    }

    public UserResponse me(Long userId) {
        return UserResponse.from(findUser(userId));
    }

    @Transactional
    public UserResponse updatePrivacyConsent(Long userId, boolean accepted) {
        User user = findUser(userId);
        user.setPrivacyConsentAt(accepted ? Instant.now(clock) : null);
        userRepository.save(user);
        return UserResponse.from(user);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = findUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw invalidCredentials();
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
        refreshTokenService.revokeAllForUser(userId);
    }

    private AuthResult issueTokens(User user) {
        String accessToken = jwtService.createAccessToken(user);
        RefreshTokenService.Issued issued = refreshTokenService.issue(user, UUID.randomUUID());
        return new AuthResult(
                accessToken,
                issued.rawToken(),
                jwtService.accessTokenTtlSeconds(),
                UserResponse.from(user));
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND, "User not found"));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private ApiException invalidCredentials() {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS, "Invalid email or password");
    }

    private void logLoginFailure(Long userId, String reason, boolean lockTriggered) {
        Map<String, String> fields = new HashMap<>();
        fields.put("reason", reason);
        if (userId != null) {
            fields.put("userId", userId.toString());
        }
        if (lockTriggered) {
            fields.put("lockTriggered", "true");
        }
        AuditLog.warn("auth.login.failed", fields);
    }
}
