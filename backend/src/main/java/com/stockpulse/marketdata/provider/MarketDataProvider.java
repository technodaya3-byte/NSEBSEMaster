package com.stockpulse.marketdata.provider;

import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.marketdata.domain.DataFreshness;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public interface MarketDataProvider {

    String code();

    QuoteData getQuote(InstrumentListing listing);

    List<PriceBar> getHistoricalPrices(InstrumentListing listing, LocalDate from, LocalDate to);

    List<IndexQuote> getMarketIndices();

    /**
     * Market-data provenance contract: every record carries the provider code, the provider-side
     * source timestamp, and an explicit freshness level. Licensed feeds are configured via
     * credentials; the MOCK provider exists only for development and automated tests and never
     * represents live market data.
     */
    record QuoteData(InstrumentListing listing, BigDecimal lastTradedPrice, BigDecimal previousClose,
                     BigDecimal openPrice, BigDecimal dayHigh, BigDecimal dayLow, long volume,
                     BigDecimal turnover, BigDecimal vwap, BigDecimal bidPrice, BigDecimal askPrice,
                     String tradingStatus, DataFreshness freshness, Instant sourceTimestamp) {
    }

    record PriceBar(LocalDate tradeDate, BigDecimal openPrice, BigDecimal highPrice,
                    BigDecimal lowPrice, BigDecimal closePrice, long volume, BigDecimal vwap) {
    }

    record IndexQuote(String code, String name, BigDecimal value, BigDecimal change,
                      BigDecimal changePercent) {
    }
}
