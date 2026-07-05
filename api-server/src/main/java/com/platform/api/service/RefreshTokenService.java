package com.platform.api.service;

import com.platform.api.exception.InvalidRefreshTokenException;
import com.platform.api.repository.RefreshTokenRepository;
import com.platform.common.entity.RefreshToken;
import com.platform.common.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Refresh tokens are opaque, single-use, and rotated on every refresh.
 *
 * Reuse-detection design: each RefreshToken row can point to the token that
 * replaced it (`replacedBy`). When a refresh request presents a token whose
 * `revokedAt` is already set, that's not just "expired" — it means either:
 *   a) the client retried a request after already consuming the token (benign), or
 *   b) an attacker is replaying a stolen token that the legitimate user
 *      already rotated past (malicious).
 * We can't distinguish these from the token alone, so the conservative,
 * industry-standard response is to treat any presented-but-already-revoked
 * token as a compromise signal and revoke the ENTIRE chain for that user —
 * forcing re-login everywhere. This is the same strategy used by Auth0 and
 * Google's OAuth refresh flow.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.jwt.refresh-token-ttl-days}")
    private long refreshTokenTtlDays;

    @Transactional
    public IssuedToken issue(User user) {
        String rawToken = generateRawToken();
        RefreshToken entity = RefreshToken.builder()
                .user(user)
                .tokenHash(sha256(rawToken))
                .expiresAt(LocalDateTime.now().plusDays(refreshTokenTtlDays))
                .build();
        refreshTokenRepository.save(entity);
        return new IssuedToken(rawToken, entity);
    }

    /**
     * Validates the presented raw token, rotates it (issues + links a
     * replacement, revokes the old one), and returns the new raw token.
     * Throws on any invalid/expired/reused/already-revoked token.
     */
    @Transactional
    public IssuedToken rotate(String rawToken) {
        String hash = sha256(rawToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token not recognized"));

        if (existing.getRevokedAt() != null) {
            // Reuse of an already-rotated token — compromise signal.
            log.warn("Refresh token reuse detected for user {}. Revoking all sessions.", existing.getUser().getId());
            revokeAllForUser(existing.getUser().getId());
            throw new InvalidRefreshTokenException("Refresh token has already been used. All sessions have been revoked for security.");
        }

        if (existing.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new InvalidRefreshTokenException("Refresh token has expired");
        }

        IssuedToken newToken = issue(existing.getUser());
        existing.setRevokedAt(LocalDateTime.now());
        existing.setReplacedBy(newToken.entity());
        refreshTokenRepository.save(existing);

        return newToken;
    }

    @Transactional
    public void revoke(String rawToken) {
        refreshTokenRepository.findByTokenHash(sha256(rawToken))
                .ifPresent(t -> {
                    t.setRevokedAt(LocalDateTime.now());
                    refreshTokenRepository.save(t);
                });
    }

    @Transactional
    public void revokeAllForUser(Long userId) {
        int revoked = refreshTokenRepository.revokeAllActiveByUserId(userId, LocalDateTime.now());
        log.info("Revoked {} active refresh token(s) for user {}", revoked, userId);
    }

    private String generateRawToken() {
        byte[] bytes = new byte[64];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes()));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public record IssuedToken(String rawToken, RefreshToken entity) {}
}
