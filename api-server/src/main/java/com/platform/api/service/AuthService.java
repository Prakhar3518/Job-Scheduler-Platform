package com.platform.api.service;

import com.platform.api.dto.AuthResponse;
import com.platform.api.dto.LoginRequest;
import com.platform.api.dto.RegisterRequest;
import com.platform.api.dto.UserSummary;
import com.platform.api.exception.BadCredentialsApiException;
import com.platform.api.exception.EmailAlreadyExistsException;
import com.platform.api.repository.RoleRepository;
import com.platform.api.repository.UserRepository;
import com.platform.api.security.JwtService;
import com.platform.common.entity.Role;
import com.platform.common.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    @Value("${app.jwt.access-token-ttl-minutes}")
    private long accessTokenTtlMinutes;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(request.email());
        }

        // Every new user gets USER by default. Granting ADMIN happens only
        // through an existing admin's action — there is no self-service
        // path to the ADMIN role anywhere in this codebase.
        Role userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new IllegalStateException("USER role not seeded — check schema seed data"));

        User user = User.builder()
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName())
                .roles(Set.of(userRole))
                .build();

        userRepository.save(user);
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(BadCredentialsApiException::new);

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsApiException();
        }
        if (!user.getIsActive()) {
            throw new BadCredentialsApiException(); // deliberately same error — don't leak account-exists info
        }

        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        RefreshTokenService.IssuedToken rotated = refreshTokenService.rotate(rawRefreshToken);
        User user = rotated.entity().getUser();
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), roleNames(user));
        return AuthResponse.of(accessToken, rotated.rawToken(), accessTokenTtlMinutes * 60, toSummary(user));
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenService.revoke(rawRefreshToken);
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), roleNames(user));
        RefreshTokenService.IssuedToken refresh = refreshTokenService.issue(user);
        return AuthResponse.of(accessToken, refresh.rawToken(), accessTokenTtlMinutes * 60, toSummary(user));
    }

    private List<String> roleNames(User user) {
        return user.getRoles().stream().map(Role::getName).toList();
    }

    private UserSummary toSummary(User user) {
        return new UserSummary(user.getId(), user.getEmail(), user.getFullName(), roleNames(user));
    }
}
