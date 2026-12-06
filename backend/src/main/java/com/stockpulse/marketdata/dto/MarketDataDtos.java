package com.stockpulse.marketdata.dto;

import com.stockpulse.marketdata.domain.DataFreshness;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class MarketDataDtos {

    private MarketDataDtos() {
    }

    public record QuoteDto(String exchange, String symbol, String companyName, String isin,
                           BigDecimal ltp, BigDecimal previousClose, BigDecimal change,
                           BigDecimal changePercent, BigDecimal open, BigDecimal high,
                           BigDecimal low, long volume, BigDecimal turnover, BigDecimal vwap,
                           BigDecimal bid, BigDecimal ask, String tradingStatus,
                           DataFreshness freshness, String provider, Instant sourceTimestamp,
                           Instant retrievedAt, boolean stale) {
    }

    public record PriceBarDto(LocalDate date, BigDecimal open, BigDecimal high, BigDecimal low,
                              BigDecimal close, long volume, BigDecimal vwap, String provider) {
    }

    public record IndexQuoteDto(String code, String name, BigDecimal value, BigDecimal change,
                                BigDecimal changePercent, String provider, DataFreshness freshness) {
    }

    public record BreadthDto(long advances, long declines, long unchanged) {
    }

    public record MarketOverviewDto(String marketStatus, List<IndexQuoteDto> indices,
                                    List<QuoteDto> topGainers, List<QuoteDto> topLosers,
                                    List<QuoteDto> mostActive, BreadthDto breadth,
                                    Instant asOf) {
    }
}
