package com.stockpulse.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stockpulse.auth.service.JwtService;
import io.jsonwebtoken.JwtException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            Duration.ofMinutes(15),
            "stockpulse");

    @Test
    void issuedTokenRoundTripsSubjectAndIssuer() {
        String token = jwtService.issueAccessToken("user@example.com", List.of("USER"));
        assertThat(jwtService.validateAndGetSubject(token)).isEqualTo("user@example.com");
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtService.issueAccessToken("user@example.com", List.of("USER"));
        String tampered = token.substring(0, token.length() - 4) + "AAAA";
        assertThatThrownBy(() -> jwtService.validateAndGetSubject(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        JwtService other = new JwtService(
                "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff",
                Duration.ofMinutes(15),
                "stockpulse");
        String token = jwtService.issueAccessToken("user@example.com", List.of("USER"));
        assertThatThrownBy(() -> other.validateAndGetSubject(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretIsRejectedAtStartup() {
        assertThatThrownBy(() -> new JwtService("short", Duration.ofMinutes(15), "stockpulse"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SP_JWT_SECRET");
    }
}
