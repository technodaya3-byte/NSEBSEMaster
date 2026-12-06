package com.stockpulse.auth.service;

import com.stockpulse.auth.domain.EmailToken;
import com.stockpulse.auth.domain.TokenPurpose;
import com.stockpulse.auth.repository.EmailTokenRepository;
import com.stockpulse.common.error.ConflictException;
import com.stockpulse.common.error.UnauthorizedException;
import com.stockpulse.user.domain.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmailTokenService {

    private final EmailTokenRepository emailTokenRepository;
    private final Clock clock;

    @Value("${app.email.verification-ttl:P2D}")
    private Duration verificationTtl;

    @Value("${app.email.reset-ttl:PT30M}")
    private Duration resetTtl;

    @Transactional
    public String issue(User user, TokenPurpose purpose) {
        Duration ttl = purpose == TokenPurpose.EMAIL_VERIFICATION ? verificationTtl : resetTtl;
        String raw = TokenHasher.newToken();
        emailTokenRepository.save(EmailToken.builder()
                .user(user)
                .tokenHash(TokenHasher.sha256(raw))
                .purpose(purpose)
                .expiresAt(Instant.now(clock).plus(ttl))
                .build());
        return raw;
    }

    @Transactional
    public User consume(String rawToken, TokenPurpose purpose) {
        EmailToken token = emailTokenRepository
                .findByTokenHashAndPurpose(TokenHasher.sha256(rawToken), purpose)
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired link"));
        if (token.isConsumed()) {
            throw new ConflictException("This link has already been used");
        }
        if (token.getExpiresAt().isBefore(Instant.now(clock))) {
            throw new UnauthorizedException("Invalid or expired link");
        }
        token.setConsumed(true);
        return token.getUser();
    }
}
