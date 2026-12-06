package com.stockpulse.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockpulse.auth.dto.AuthDtos.LoginRequest;
import com.stockpulse.auth.dto.AuthDtos.RegisterRequest;
import com.stockpulse.auth.domain.RefreshToken;
import com.stockpulse.auth.domain.TokenPurpose;
import com.stockpulse.auth.service.AuthService;
import com.stockpulse.auth.service.EmailService;
import com.stockpulse.auth.service.EmailTokenService;
import com.stockpulse.auth.service.JwtService;
import com.stockpulse.auth.service.RefreshTokenService;
import com.stockpulse.common.error.ConflictException;
import com.stockpulse.common.error.UnauthorizedException;
import com.stockpulse.user.domain.Role;
import com.stockpulse.user.domain.RoleName;
import com.stockpulse.user.domain.User;
import com.stockpulse.user.repository.RoleRepository;
import com.stockpulse.user.repository.UserRepository;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private EmailTokenService emailTokenService;

    @Mock
    private EmailService emailService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, roleRepository, passwordEncoder,
                jwtService, refreshTokenService, emailTokenService, emailService);
    }

    private Role userRole() {
        return Role.builder().id(UUID.randomUUID()).name(RoleName.USER).build();
    }

    @Test
    void registerCreatesUserWithUserRoleAndSendsVerificationEmail() {
        RegisterRequest request = new RegisterRequest("User@Example.com", "s3cretpass", "Asha Rao");
        when(userRepository.existsByEmail("user@example.com")).thenReturn(false);
        lenient().when(roleRepository.findByName(RoleName.USER))
                .thenReturn(Optional.of(userRole()));
        when(userRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(emailTokenService.issue(any(), any())).thenReturn("raw-token");

        authService.register(request);

        verify(emailService).sendVerificationEmail("user@example.com", "raw-token");
    }

    @Test
    void registerWithDuplicateEmailIsRejected() {
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("taken@example.com", "s3cretpass", "Duplicate")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginWithValidCredentialsReturnsTokens() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .email("user@example.com")
                .passwordHash("hash")
                .fullName("Asha Rao")
                .roles(Set.of(userRole()))
                .build();
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("s3cretpass", "hash")).thenReturn(true);
        when(jwtService.issueAccessToken(any(), any())).thenReturn("access");
        when(refreshTokenService.issue(any()))
                .thenReturn(new RefreshTokenService.IssuedPair("refresh",
                        RefreshToken.builder().build()));

        var response = authService.login("user@example.com", "s3cretpass");

        assertThat(response.tokens().accessToken()).isEqualTo("access");
        assertThat(response.tokens().refreshToken()).isEqualTo("refresh");
        assertThat(response.user().roles()).containsExactly("USER");
        assertThat(response.user().email()).isEqualTo("user@example.com");
    }

    @Test
    void loginWithWrongPasswordIsRejected() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .email("user@example.com")
                .passwordHash("hash")
                .fullName("Asha Rao")
                .build();
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongpass", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login("user@example.com", "wrongpass"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Invalid email or password");
    }

    @Test
    void loginWithUnknownEmailIsRejected() {
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login("ghost@example.com", "whatever"))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void verifyEmailMarksUserVerified() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .email("user@example.com")
                .emailVerified(false)
                .build();
        when(emailTokenService.consume("raw-token", TokenPurpose.EMAIL_VERIFICATION))
                .thenReturn(user);

        authService.verifyEmail("raw-token");

        assertThat(user.isEmailVerified()).isTrue();
    }
}
