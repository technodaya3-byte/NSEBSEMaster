package com.stockpulse.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    @Value("${app.email.mode:console}")
    private String mode;

    @Value("${app.frontend.base-url}")
    private String frontendBaseUrl;

    public void sendVerificationEmail(String to, String token) {
        String link = frontendBaseUrl + "/verify-email?token=" + token;
        if ("smtp".equalsIgnoreCase(mode)) {
            deliver(to, "Verify your StockPulse account",
                    "Confirm your email address: " + link);
        } else {
            log.info("[DEV EMAIL] verification link for {}: {}", to, link);
        }
    }

    public void sendPasswordResetEmail(String to, String token) {
        String link = frontendBaseUrl + "/reset-password?token=" + token;
        if ("smtp".equalsIgnoreCase(mode)) {
            deliver(to, "Reset your StockPulse password",
                    "Reset your password: " + link);
        } else {
            log.info("[DEV EMAIL] password reset link for {}: {}", to, link);
        }
    }

    private void deliver(String to, String subject, String body) {
        log.info("Sending email to={} subject={} (transport not configured in Phase 1)", to, subject);
    }
}
