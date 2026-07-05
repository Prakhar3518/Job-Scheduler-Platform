package com.platform.api.service;

import com.platform.api.dto.LoginRequest;
import com.platform.api.dto.RegisterRequest;
import com.platform.api.exception.BadCredentialsApiException;
import com.platform.api.exception.EmailAlreadyExistsException;
import com.platform.api.repository.RoleRepository;
import com.platform.api.repository.UserRepository;
import com.platform.api.security.JwtService;
import com.platform.common.entity.RefreshToken;
import com.platform.common.entity.Role;
import com.platform.common.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * These tests focus on the two things most worth guarding with unit tests
 * in an auth service: (1) that we never leak "this email doesn't exist" vs
 * "this password is wrong" as distinguishable errors — both return the same
 * BadCredentialsApiException — and (2) that self-registration can never
 * produce an ADMIN account, since that's a common real-world privilege
 * escalation bug when someone "simplifies" this code later.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    private Role userRole;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "accessTokenTtlMinutes", 15L);
        userRole = Role.builder().id(2).name("USER").build();
    }

    @Test
    void registerCreatesUserWithOnlyUserRole_neverAdmin() {
        RegisterRequest request = new RegisterRequest("new@test.com", "password123", "New User");

        when(userRepository.existsByEmail("new@test.com")).thenReturn(false);
        when(roleRepository.findByName("USER")).thenReturn(Optional.of(userRole));
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });
        when(jwtService.generateAccessToken(any(), any(), any())).thenReturn("access-token");
        when(refreshTokenService.issue(any())).thenReturn(
                new RefreshTokenService.IssuedToken("raw-refresh", mock(RefreshToken.class)));

        authService.register(request);

        var captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User savedUser = captor.getValue();

        assertThat(savedUser.getRoles()).hasSize(1);
        assertThat(savedUser.getRoles()).extracting(Role::getName).containsExactly("USER");
        assertThat(savedUser.getRoles()).extracting(Role::getName).doesNotContain("ADMIN");
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("existing@test.com", "password123", "Someone");
        when(userRepository.existsByEmail("existing@test.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(EmailAlreadyExistsException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void loginWithNonexistentEmail_throwsSameErrorAsWrongPassword() {
        LoginRequest request = new LoginRequest("ghost@test.com", "whatever");
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsApiException.class);
    }

    @Test
    void loginWithWrongPassword_throwsBadCredentials() {
        User user = User.builder()
                .id(1L).email("user@test.com").passwordHash("hashed")
                .isActive(true).roles(Set.of(userRole)).build();

        LoginRequest request = new LoginRequest("user@test.com", "wrong-password");
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsApiException.class);
    }

    @Test
    void loginWithDeactivatedAccount_throwsBadCredentials_notADistinctError() {
        // Deliberately verifying we do NOT leak "account disabled" as a
        // distinct error type — that would let an attacker enumerate which
        // emails belong to deactivated accounts.
        User user = User.builder()
                .id(1L).email("disabled@test.com").passwordHash("hashed")
                .isActive(false).roles(Set.of(userRole)).build();

        LoginRequest request = new LoginRequest("disabled@test.com", "correct-password");
        when(userRepository.findByEmail("disabled@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-password", "hashed")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsApiException.class);
    }

    @Test
    void successfulLoginIssuesAccessAndRefreshTokens() {
        User user = User.builder()
                .id(1L).email("user@test.com").passwordHash("hashed")
                .isActive(true).roles(Set.of(userRole)).build();

        LoginRequest request = new LoginRequest("user@test.com", "correct-password");
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-password", "hashed")).thenReturn(true);
        when(jwtService.generateAccessToken(1L, "user@test.com", java.util.List.of("USER")))
                .thenReturn("access-token-123");
        when(refreshTokenService.issue(user)).thenReturn(
                new RefreshTokenService.IssuedToken("refresh-token-abc", mock(RefreshToken.class)));

        var response = authService.login(request);

        assertThat(response.accessToken()).isEqualTo("access-token-123");
        assertThat(response.refreshToken()).isEqualTo("refresh-token-abc");
        assertThat(response.user().email()).isEqualTo("user@test.com");
    }
}
