package com.stockpulse.instrument.repository;

import com.stockpulse.instrument.domain.InstrumentListing;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstrumentListingRepository extends JpaRepository<InstrumentListing, UUID> {

    @EntityGraph(attributePaths = {"exchange", "instrument", "instrument.company"})
    Optional<InstrumentListing> findByExchangeCodeIgnoreCaseAndExchangeSymbolIgnoreCase(
            String exchangeCode, String exchangeSymbol);

    @EntityGraph(attributePaths = {"exchange"})
    List<InstrumentListing> findByInstrumentIdIn(List<UUID> instrumentIds);

    Optional<InstrumentListing> findByInstrumentIdAndExchangeId(UUID instrumentId, UUID exchangeId);
}
