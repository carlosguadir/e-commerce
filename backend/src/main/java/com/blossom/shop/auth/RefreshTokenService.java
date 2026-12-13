package com.blossom.shop.auth;

import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import com.blossom.shop.shared.security.AuditLog;
import com.blossom.shop.shared.security.JwtProperties;
import com.blossom.shop.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository repository;
    private final JwtProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
            RefreshTokenRepository repository,
            JwtProperties properties,
            Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public Issued issue(User user, UUID familyId) {
        String rawToken = generateRawToken();
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setFamilyId(familyId);
        token.setTokenHash(hash(rawToken));
        token.setExpiresAt(Instant.now(clock).plus(properties.refreshTokenTtl()));
        repository.save(token);
        return new Issued(rawToken);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Rotation rotate(String rawToken) {
        Instant now = Instant.now(clock);
        RefreshToken token = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new ApiException(
                        ErrorCode.INVALID_REFRESH_TOKEN, "Invalid refresh token"));

        if (token.getRevokedAt() != null) {
            logRefreshReuse(token);
            repository.revokeFamily(token.getFamilyId(), now);
            throw new ApiException(
                    ErrorCode.REFRESH_TOKEN_REUSED, "Refresh token reuse detected");
        }

        if (!token.getExpiresAt().isAfter(now)) {
            token.setRevokedAt(now);
            repository.save(token);
            throw new ApiException(
                    ErrorCode.INVALID_REFRESH_TOKEN, "Refresh token expired");
        }

        token.setRevokedAt(now);
        String rawNext = generateRawToken();
        RefreshToken next = new RefreshToken();
        next.setUser(token.getUser());
        next.setFamilyId(token.getFamilyId());
        next.setTokenHash(hash(rawNext));
        next.setExpiresAt(now.plus(properties.refreshTokenTtl()));
        repository.save(next);

        token.setReplacedBy(next.getId());
        repository.save(token);
        return new Rotation(token.getUser(), rawNext);
    }

    @Transactional
    public void revokeByToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        repository.findByTokenHash(hash(rawToken))
                .ifPresent(token -> repository.revokeFamily(token.getFamilyId(), Instant.now(clock)));
    }

    @Transactional
    public void revokeAllForUser(Long userId) {
        repository.revokeAllForUser(userId, Instant.now(clock));
    }

    private void logRefreshReuse(RefreshToken token) {
        Map<String, String> fields = new HashMap<>();
        fields.put("familyId", token.getFamilyId().toString());
        if (token.getUser().getId() != null) {
            fields.put("userId", token.getUser().getId().toString());
        }
        AuditLog.warn("auth.refresh.reused", fields);
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public record Issued(String rawToken) {
    }

    public record Rotation(User user, String rawToken) {
    }
}
