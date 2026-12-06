package com.stockpulse.instrument.repository;

import com.stockpulse.instrument.domain.Exchange;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExchangeRepository extends JpaRepository<Exchange, UUID> {

    Optional<Exchange> findByCodeIgnoreCase(String code);
}
