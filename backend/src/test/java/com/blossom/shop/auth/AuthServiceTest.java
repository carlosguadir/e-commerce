package com.blossom.shop.auth;

import com.blossom.shop.auth.dto.ChangePasswordRequest;
import com.blossom.shop.auth.dto.LoginRequest;
import com.blossom.shop.auth.dto.RegisterRequest;
import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import com.blossom.shop.user.Role;
import com.blossom.shop.user.User;
import com.blossom.shop.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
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
class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private JwtService jwtService;
    @Mock
    private PasswordEncoder passwordEncoder;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(
                userRepository,
                refreshTokenService,
                jwtService,
                passwordEncoder,
                new PrivacyProperties(false),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndIssuesTokens() {
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(false);
        when(passwordEncoder.encode("correct-horse")).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.createAccessToken(any(User.class))).thenReturn("access-token");
        when(jwtService.accessTokenTtlSeconds()).thenReturn(900L);
        when(refreshTokenService.issue(any(User.class), any(UUID.class)))
                .thenReturn(new RefreshTokenService.Issued("refresh-token"));

        AuthResult result = service.register(
                new RegisterRequest(" Ada Lovelace ", " Ada@Example.com ", "correct-horse", null));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Ada Lovelace");
        assertThat(saved.getEmail()).isEqualTo("ada@example.com");
        assertThat(saved.getPasswordHash()).isEqualTo("encoded-password");
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.isMustChangePassword()).isFalse();
        assertThat(result.accessToken()).isEqualTo("access-token");
        assertThat(result.refreshToken()).isEqualTo("refresh-token");
        assertThat(result.expiresIn()).isEqualTo(900);
        assertThat(result.user().email()).isEqualTo("ada@example.com");
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(
                new RegisterRequest("Ada", "ada@example.com", "correct-horse", null)))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginLocksAccountAfterFiveFailures() {
        User user = existingUser();
        user.setFailedLoginAttempts(4);
        when(userRepository.findByEmailIgnoreCase("bob@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded-password")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThatThrownBy(() -> service.login(new LoginRequest("bob@example.com", "wrong-password")))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS));

        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getLockedUntil()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        verify(userRepository).save(user);
    }

    @Test
    void loginRejectsLockedAccountWithoutCheckingPassword() {
        User user = existingUser();
        user.setLockedUntil(NOW.plus(Duration.ofMinutes(1)));
        when(userRepository.findByEmailIgnoreCase("bob@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.login(new LoginRequest("bob@example.com", "correct-horse")))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS));

        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    void loginResetsFailuresAfterSuccessfulPassword() {
        User user = existingUser();
        user.setFailedLoginAttempts(2);
        when(userRepository.findByEmailIgnoreCase("bob@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-horse", "encoded-password")).thenReturn(true);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.createAccessToken(user)).thenReturn("access-token");
        when(jwtService.accessTokenTtlSeconds()).thenReturn(900L);
        when(refreshTokenService.issue(any(User.class), any(UUID.class)))
                .thenReturn(new RefreshTokenService.Issued("refresh-token"));

        AuthResult result = service.login(new LoginRequest("bob@example.com", "correct-horse"));

        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getLockedUntil()).isNull();
        assertThat(result.accessToken()).isEqualTo("access-token");
    }

    @Test
    void refreshDelegatesRotationAndIssuesAccessToken() {
        User user = existingUser();
        when(refreshTokenService.rotate("old-refresh"))
                .thenReturn(new RefreshTokenService.Rotation(user, "new-refresh"));
        when(jwtService.createAccessToken(user)).thenReturn("access-token");
        when(jwtService.accessTokenTtlSeconds()).thenReturn(900L);

        AuthResult result = service.refresh("old-refresh");

        assertThat(result.accessToken()).isEqualTo("access-token");
        assertThat(result.refreshToken()).isEqualTo("new-refresh");
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        User user = existingUser();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded-password")).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(
                7L, new ChangePasswordRequest("wrong-password", "new-correct-horse")))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS));

        verify(refreshTokenService, never()).revokeAllForUser(any());
    }

    @Test
    void changePasswordUpdatesHashAndRevokesRefreshTokens() {
        User user = existingUser();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-horse", "encoded-password")).thenReturn(true);
        when(passwordEncoder.encode("new-correct-horse")).thenReturn("new-encoded-password");
        when(userRepository.save(user)).thenReturn(user);

        service.changePassword(7L, new ChangePasswordRequest("correct-horse", "new-correct-horse"));

        assertThat(user.getPasswordHash()).isEqualTo("new-encoded-password");
        assertThat(user.isMustChangePassword()).isFalse();
        verify(refreshTokenService).revokeAllForUser(7L);
    }

    private User existingUser() {
        User user = new User();
        user.setName("Bob");
        user.setEmail("bob@example.com");
        user.setPasswordHash("encoded-password");
        user.setRole(Role.USER);
        return user;
    }
}
