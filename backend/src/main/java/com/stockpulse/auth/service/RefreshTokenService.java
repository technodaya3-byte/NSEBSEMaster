package com.stockpulse.auth.service;

import com.stockpulse.auth.domain.RefreshToken;
import com.stockpulse.auth.repository.RefreshTokenRepository;
import com.stockpulse.common.error.UnauthorizedException;
import com.stockpulse.user.domain.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    @Value("${app.refresh-token.ttl}")
    private Duration ttl;

    @Transactional
    public IssuedPair issue(User user) {
        String raw = TokenHasher.newToken();
        RefreshToken saved = refreshTokenRepository.save(RefreshToken.builder()
                .user(user)
                .tokenHash(TokenHasher.sha256(raw))
                .familyId(UUID.randomUUID())
                .expiresAt(Instant.now(clock).plus(ttl))
                .build());
        return new IssuedPair(raw, saved);
    }

    @Transactional
    public IssuedPair rotate(String rawToken) {
        RefreshToken stored = refreshTokenRepository
                .findByTokenHash(TokenHasher.sha256(rawToken))
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));
        if (stored.isRevoked() || stored.isRotated()) {
            refreshTokenRepository.revokeFamily(stored.getFamilyId());
            throw new UnauthorizedException(
                    "Refresh token reuse detected. All sessions for this token family were revoked.");
        }
        if (stored.getExpiresAt().isBefore(Instant.now(clock))) {
            throw new UnauthorizedException("Refresh token expired");
        }
        stored.setRotated(true);
        String nextRaw = TokenHasher.newToken();
        RefreshToken next = refreshTokenRepository.save(RefreshToken.builder()
                .user(stored.getUser())
                .tokenHash(TokenHasher.sha256(nextRaw))
                .familyId(stored.getFamilyId())
                .expiresAt(Instant.now(clock).plus(ttl))
                .build());
        return new IssuedPair(nextRaw, next);
    }

    @Transactional
    public void revoke(String rawToken) {
        refreshTokenRepository.findByTokenHash(TokenHasher.sha256(rawToken))
                .ifPresent(token -> token.setRevoked(true));
    }

    @Transactional
    public void revokeAllFor(User user) {
        refreshTokenRepository.revokeAllByUser(user.getId());
    }

    public record IssuedPair(String rawToken, RefreshToken entity) {
    }
}
