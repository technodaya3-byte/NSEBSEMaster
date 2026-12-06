package com.stockpulse.auth.service;

import com.stockpulse.auth.dto.AuthDtos.AuthResponse;
import com.stockpulse.auth.dto.AuthDtos.AuthUser;
import com.stockpulse.auth.dto.AuthDtos.RegisterRequest;
import com.stockpulse.auth.dto.AuthDtos.TokenPair;
import com.stockpulse.auth.domain.TokenPurpose;
import com.stockpulse.common.error.ConflictException;
import com.stockpulse.common.error.UnauthorizedException;
import com.stockpulse.user.domain.Role;
import com.stockpulse.user.domain.RoleName;
import com.stockpulse.user.domain.User;
import com.stockpulse.user.repository.RoleRepository;
import com.stockpulse.user.repository.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final EmailTokenService emailTokenService;
    private final EmailService emailService;

    @Transactional
    public void register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email().toLowerCase())) {
            throw new ConflictException("An account with this email already exists");
        }
        Role userRole = roleRepository.findByName(RoleName.USER)
                .orElseThrow(() -> new IllegalStateException("USER role missing; run migrations"));
        User user = userRepository.save(User.builder()
                .email(request.email().toLowerCase())
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName().trim())
                .roles(java.util.Set.of(userRole))
                .build());
        String token = emailTokenService.issue(user, TokenPurpose.EMAIL_VERIFICATION);
        emailService.sendVerificationEmail(user.getEmail(), token);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(String email, String password) {
        User user = userRepository.findByEmail(email.toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        if (!user.isEnabled() || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        return buildAuthResponse(user);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        RefreshTokenService.IssuedPair pair = refreshTokenService.rotate(rawRefreshToken);
        return buildAuthResponse(pair.entity().getUser(), pair.rawToken());
    }

    private AuthResponse buildAuthResponse(User user, String refreshToken) {
        List<String> roles = user.getRoles().stream()
                .map(Role::getName)
                .map(Enum::name)
                .toList();
        String access = jwtService.issueAccessToken(user.getEmail(), roles);
        return new AuthResponse(
                new TokenPair(access, refreshToken),
                new AuthUser(user.getId().toString(), user.getEmail(), user.getFullName(),
                        user.isEmailVerified(), roles));
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenService.revoke(rawRefreshToken);
    }

    @Transactional
    public void verifyEmail(String token) {
        User user = emailTokenService.consume(token, TokenPurpose.EMAIL_VERIFICATION);
        user.setEmailVerified(true);
    }

    @Transactional(readOnly = true)
    public void forgotPassword(String email) {
        userRepository.findByEmail(email.toLowerCase()).ifPresent(user -> {
            String token = emailTokenService.issue(user, TokenPurpose.PASSWORD_RESET);
            emailService.sendPasswordResetEmail(user.getEmail(), token);
        });
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        User user = emailTokenService.consume(token, TokenPurpose.PASSWORD_RESET);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        refreshTokenService.revokeAllFor(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        List<String> roles = user.getRoles().stream()
                .map(Role::getName)
                .map(Enum::name)
                .toList();
        String access = jwtService.issueAccessToken(user.getEmail(), roles);
        RefreshTokenService.IssuedPair pair = refreshTokenService.issue(user);
        return new AuthResponse(
                new TokenPair(access, pair.rawToken()),
                new AuthUser(user.getId().toString(), user.getEmail(), user.getFullName(),
                        user.isEmailVerified(), roles));
    }
}

