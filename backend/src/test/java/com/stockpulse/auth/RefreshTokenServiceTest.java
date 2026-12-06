package com.stockpulse.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.stockpulse.auth.domain.RefreshToken;
import com.stockpulse.auth.repository.RefreshTokenRepository;
import com.stockpulse.auth.service.RefreshTokenService;
import com.stockpulse.auth.service.TokenHasher;
import com.stockpulse.common.error.UnauthorizedException;
import com.stockpulse.user.domain.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Instant NOW = Instant.parse("2025-01-01T00:00:00Z");

    @Mock
    private RefreshTokenRepository repository;

    private RefreshTokenService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(repository,
                Clock.fixed(NOW, ZoneOffset.UTC));
        ReflectionTestUtils.setField(service, "ttl", Duration.ofDays(30));
        user = User.builder().id(UUID.randomUUID()).email("user@example.com").build();
    }

    @Test
    void issueStoresOnlyTheHashOfTheRawToken() {
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        RefreshTokenService.IssuedPair issued = service.issue(user);

        assertThat(issued.rawToken()).isNotBlank();
        assertThat(issued.entity().getUser()).isEqualTo(user);
        assertThat(issued.entity().getTokenHash()).hasSize(64);
        assertThat(issued.entity().getTokenHash())
                .isEqualTo(TokenHasher.sha256(issued.rawToken()));
        assertThat(issued.rawToken()).doesNotContain(issued.entity().getTokenHash());
        assertThat(issued.entity().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(30)));
    }

    @Test
    void rotateAcceptsValidTokenAndIssuesNewTokenInSameFamily() {
        String raw = "valid-raw";
        UUID familyId = UUID.randomUUID();
        RefreshToken stored = RefreshToken.builder()
                .user(user)
                .tokenHash(TokenHasher.sha256(raw))
                .familyId(familyId)
                .expiresAt(NOW.plus(Duration.ofDays(1)))
                .build();
        when(repository.findByTokenHash(stored.getTokenHash())).thenReturn(Optional.of(stored));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        RefreshTokenService.IssuedPair pair = service.rotate(raw);

        assertThat(stored.isRotated()).isTrue();
        assertThat(pair.entity().getFamilyId()).isEqualTo(familyId);
        assertThat(pair.entity().getTokenHash()).isNotEqualTo(stored.getTokenHash());
        assertThat(pair.rawToken()).isNotBlank();
    }

    @Test
    void rotatedTokenReuseRevokesWholeFamily() {
        UUID familyId = UUID.randomUUID();
        RefreshToken replayed = RefreshToken.builder()
                .user(user)
                .tokenHash(TokenHasher.sha256("replayed-raw"))
                .familyId(familyId)
                .rotated(true)
                .expiresAt(NOW.plus(Duration.ofDays(1)))
                .build();
        when(repository.findByTokenHash(replayed.getTokenHash()))
                .thenReturn(Optional.of(replayed));

        assertThatThrownBy(() -> service.rotate("replayed-raw"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("reuse detected");
    }

    @Test
    void expiredTokenIsRejected() {
        String raw = "expired-raw";
        RefreshToken expired = RefreshToken.builder()
                .user(user)
                .tokenHash(TokenHasher.sha256(raw))
                .familyId(UUID.randomUUID())
                .expiresAt(NOW.minusSeconds(1))
                .build();
        when(repository.findByTokenHash(expired.getTokenHash())).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.rotate(raw))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("expired");
    }
}
