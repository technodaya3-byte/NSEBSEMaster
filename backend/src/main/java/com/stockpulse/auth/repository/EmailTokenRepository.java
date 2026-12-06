package com.stockpulse.auth.repository;

import com.stockpulse.auth.domain.EmailToken;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailTokenRepository extends JpaRepository<EmailToken, UUID> {

    Optional<EmailToken> findByTokenHashAndPurpose(String tokenHash, com.stockpulse.auth.domain.TokenPurpose purpose);
}
