package com.blossom.shop.auth;

import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import com.blossom.shop.shared.security.AuditLog;
import com.blossom.shop.shared.security.JwtProperties;
import com.blossom.shop.user.Role;
import com.blossom.shop.user.User;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private RefreshTokenRepository repository;

    private RefreshTokenService service;
    private User user;

    private final Logger auditLogger = (Logger) LoggerFactory.getLogger(AuditLog.LOGGER_NAME);
    private final ListAppender<ILoggingEvent> auditAppender = new ListAppender<>();

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties(
                "blossom-api",
                "blossom-web",
                "test-kid",
                "unused",
                "unused",
                "",
                "",
                java.util.List.of(),
                Duration.ofMinutes(15),
                Duration.ofDays(7));
        service = new RefreshTokenService(
                repository,
                properties,
                Clock.fixed(NOW, ZoneOffset.UTC));

        user = new User();
        user.setEmail("ada@example.com");
        user.setRole(Role.USER);

        auditAppender.start();
        auditLogger.addAppender(auditAppender);
    }

    @AfterEach
    void detachAuditAppender() {
        auditLogger.detachAppender(auditAppender);
    }

    @Test
    void issueStoresOnlyAHashWithConfiguredExpiry() {
        UUID familyId = UUID.randomUUID();

        RefreshTokenService.Issued issued = service.issue(user, familyId);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        RefreshToken saved = captor.getValue();

        assertThat(issued.rawToken()).isNotBlank();
        assertThat(saved.getTokenHash()).hasSize(64).isNotEqualTo(issued.rawToken());
        assertThat(saved.getFamilyId()).isEqualTo(familyId);
        assertThat(saved.getUser()).isSameAs(user);
        assertThat(saved.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(saved.getRevokedAt()).isNull();
    }

    @Test
    void rotateRevokesOldTokenAndIssuesNextInSameFamily() {
        UUID familyId = UUID.randomUUID();
        RefreshToken current = activeToken(familyId);
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(current));

        RefreshTokenService.Rotation rotation = service.rotate("raw-refresh-token");

        assertThat(rotation.user()).isSameAs(user);
        assertThat(rotation.rawToken()).isNotBlank();

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository, org.mockito.Mockito.times(2)).save(captor.capture());
        List<RefreshToken> saved = captor.getAllValues();

        assertThat(saved.get(0).getFamilyId()).isEqualTo(familyId);
        assertThat(saved.get(0).getRevokedAt()).isNull();
        assertThat(saved.get(0).getTokenHash()).isNotEqualTo(current.getTokenHash());
        assertThat(saved.get(1)).isSameAs(current);
        assertThat(current.getRevokedAt()).isEqualTo(NOW);
    }

    @Test
    void rotateDetectsReuseAndRevokesWholeFamily() {
        UUID familyId = UUID.randomUUID();
        RefreshToken reused = activeToken(familyId);
        reused.setRevokedAt(NOW.minusSeconds(1));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(reused));

        assertThatThrownBy(() -> service.rotate("raw-refresh-token"))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.REFRESH_TOKEN_REUSED));

        verify(repository).revokeFamily(familyId, NOW);
        verify(repository, never()).save(any(RefreshToken.class));

        assertThat(auditAppender.list).hasSize(1);
        ILoggingEvent logged = auditAppender.list.get(0);
        assertThat(logged.getFormattedMessage()).isEqualTo("auth.refresh.reused");
        assertThat(logged.getMDCPropertyMap())
                .containsEntry("event", "auth.refresh.reused")
                .containsEntry("familyId", familyId.toString())
                .doesNotContainKey("userId");
        assertThat(logged.getMDCPropertyMap().values())
                .noneMatch(value -> value.contains("raw-refresh-token"));
    }

    @Test
    void rotateRejectsExpiredTokenAndMarksItRevoked() {
        UUID familyId = UUID.randomUUID();
        RefreshToken expired = activeToken(familyId);
        expired.setExpiresAt(NOW.minusSeconds(1));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.rotate("raw-refresh-token"))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN));

        assertThat(expired.getRevokedAt()).isEqualTo(NOW);
        verify(repository).save(expired);
    }

    @Test
    void rotateRejectsUnknownToken() {
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rotate("unknown"))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN));
    }

    private RefreshToken activeToken(UUID familyId) {
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setFamilyId(familyId);
        token.setTokenHash("a".repeat(64));
        token.setExpiresAt(NOW.plus(Duration.ofDays(1)));
        return token;
    }
}
