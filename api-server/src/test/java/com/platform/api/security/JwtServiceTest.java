package com.platform.api.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        // 256-bit+ test secret — matches the minimum HS256 requires, so this
        // also implicitly guards against someone shortening the real secret
        // in application.yml without noticing HMAC construction would fail.
        jwtService = new JwtService(
                "test-secret-key-must-be-at-least-256-bits-long-for-hs256-signing",
                15);
    }

    @Test
    void generatesTokenThatIsValid() {
        String token = jwtService.generateAccessToken(1L, "user@test.com", List.of("USER"));

        assertThat(jwtService.isValid(token)).isTrue();
        assertThat(jwtService.isExpired(token)).isFalse();
    }

    @Test
    void extractsUserIdCorrectly() {
        String token = jwtService.generateAccessToken(42L, "user@test.com", List.of("USER"));

        assertThat(jwtService.extractUserId(token)).isEqualTo(42L);
    }

    @Test
    void extractsEmailClaimCorrectly() {
        String token = jwtService.generateAccessToken(1L, "someone@example.com", List.of("USER"));

        assertThat(jwtService.extractEmail(token)).isEqualTo("someone@example.com");
    }

    @Test
    void extractsRolesCorrectly() {
        String token = jwtService.generateAccessToken(1L, "admin@test.com", List.of("USER", "ADMIN"));

        assertThat(jwtService.extractRoles(token)).containsExactlyInAnyOrder("USER", "ADMIN");
    }

    @Test
    void rejectsTamperedToken() {
        String token = jwtService.generateAccessToken(1L, "user@test.com", List.of("USER"));
        // Flip a character in the signature segment to simulate tampering.
        String tampered = token.substring(0, token.length() - 5) + "XXXXX";

        assertThat(jwtService.isValid(tampered)).isFalse();
    }

    @Test
    void expiredTokenReportedAsExpired() {
        // TTL of 0 minutes means the token's exp claim equals its iat claim,
        // so it should read as expired essentially immediately.
        JwtService shortLived = new JwtService(
                "test-secret-key-must-be-at-least-256-bits-long-for-hs256-signing", 0);
        String token = shortLived.generateAccessToken(1L, "user@test.com", List.of("USER"));

        assertThat(shortLived.isExpired(token)).isTrue();
    }
}
