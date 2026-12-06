package com.stockpulse.marketdata.repository;

import com.stockpulse.marketdata.domain.HistoricalPrice;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricalPriceRepository extends JpaRepository<HistoricalPrice, UUID> {

    List<HistoricalPrice> findByListingIdAndTradeDateBetweenOrderByTradeDateAsc(
            UUID listingId, LocalDate from, LocalDate to);
}
