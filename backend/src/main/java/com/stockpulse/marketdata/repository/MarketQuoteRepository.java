package com.stockpulse.marketdata.repository;

import com.stockpulse.marketdata.domain.MarketQuote;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MarketQuoteRepository extends JpaRepository<MarketQuote, UUID> {

    Optional<MarketQuote> findByListingId(UUID listingId);

    @Query("""
            select q from MarketQuote q
            join fetch q.listing l
            join fetch l.instrument i
            join fetch l.exchange e
            where q.changePercent is not null
            order by q.changePercent desc
            """)
    List<MarketQuote> findTopGainers(Pageable pageable);

    @Query("""
            select q from MarketQuote q
            join fetch q.listing l
            join fetch l.instrument i
            join fetch l.exchange e
            where q.changePercent is not null
            order by q.changePercent asc
            """)
    List<MarketQuote> findTopLosers(Pageable pageable);

    @Query("""
            select q from MarketQuote q
            join fetch q.listing l
            join fetch l.instrument i
            join fetch l.exchange e
            order by q.volume desc
            """)
    List<MarketQuote> findMostActive(Pageable pageable);

    @Query("""
            select q from MarketQuote q
            join fetch q.listing l
            join fetch l.instrument i
            join fetch l.exchange e
            where q.retrievedAt < :cutoff
            order by q.retrievedAt asc
            """)
    List<MarketQuote> findStale(@Param("cutoff") Instant cutoff, Pageable pageable);

    long countByChangeAmountGreaterThan(BigDecimal value);

    long countByChangeAmountLessThan(BigDecimal value);
}
