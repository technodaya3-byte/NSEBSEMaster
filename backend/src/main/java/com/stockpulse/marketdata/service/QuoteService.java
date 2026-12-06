package com.stockpulse.marketdata.service;

import com.stockpulse.common.error.ResourceNotFoundException;
import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.instrument.repository.InstrumentListingRepository;
import com.stockpulse.marketdata.domain.DataFreshness;
import com.stockpulse.marketdata.domain.MarketQuote;
import com.stockpulse.marketdata.dto.MarketDataDtos.QuoteDto;
import com.stockpulse.marketdata.provider.MarketDataGateway;
import com.stockpulse.marketdata.provider.MarketDataProvider.QuoteData;
import com.stockpulse.marketdata.repository.MarketQuoteRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class QuoteService {

    private static final Duration CLOSED_MAX_AGE = Duration.ofHours(12);
    private static final Duration DISPLAY_STALE_AFTER = Duration.ofMinutes(15);

    private final InstrumentListingRepository listingRepository;
    private final MarketQuoteRepository quoteRepository;
    private final MarketDataGateway gateway;
    private final MarketHoursService marketHoursService;
    private final Clock clock;

    @Value("${app.market.quote-ttl:PT15S}")
    private Duration quoteTtl;

    @Transactional
    public QuoteDto getQuote(String exchange, String symbol, boolean forceRefresh) {
        InstrumentListing listing = resolveListing(exchange, symbol);
        Optional<MarketQuote> existing = quoteRepository.findByListingId(listing.getId());
        if (!forceRefresh && existing.isPresent() && isUsable(existing.get())) {
            return toDto(existing.get());
        }
        return refreshQuote(listing, existing.orElse(null));
    }

    @Transactional
    public QuoteDto refreshQuote(InstrumentListing listing, MarketQuote existing) {
        MarketDataGateway.QuoteResult result = gateway.quote(listing);
        QuoteData data = result.data();
        MarketQuote quote = existing == null
                ? MarketQuote.builder().listing(listing).build()
                : existing;
        quote.setLastTradedPrice(data.lastTradedPrice());
        quote.setPreviousClose(data.previousClose());
        quote.setOpenPrice(data.openPrice());
        quote.setDayHigh(data.dayHigh());
        quote.setDayLow(data.dayLow());
        quote.setVolume(data.volume());
        quote.setTurnover(data.turnover());
        quote.setVwap(data.vwap());
        quote.setBidPrice(data.bidPrice());
        quote.setAskPrice(data.askPrice());
        quote.setTradingStatus(data.tradingStatus());
        quote.setFreshness(data.freshness());
        quote.setProviderCode(result.providerCode());
        quote.setSourceTimestamp(data.sourceTimestamp());
        quote.setRetrievedAt(Instant.now(clock));
        applyChange(quote);
        MarketQuote saved = quoteRepository.save(quote);
        return toDto(saved);
    }

    @Transactional
    public QuoteDto refreshTracked(MarketQuote quote) {
        return refreshQuote(quote.getListing(), quote);
    }

    private void applyChange(MarketQuote quote) {
        if (quote.getPreviousClose() == null) {
            return;
        }
        BigDecimal change = quote.getLastTradedPrice().subtract(quote.getPreviousClose());
        quote.setChangeAmount(change.setScale(2, RoundingMode.HALF_UP));
        if (quote.getPreviousClose().compareTo(BigDecimal.ZERO) != 0) {
            quote.setChangePercent(change
                    .divide(quote.getPreviousClose(), 6, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(4, RoundingMode.HALF_UP));
        }
    }

    private boolean isUsable(MarketQuote quote) {
        Duration maxAge = marketHoursService.isOpen() ? quoteTtl : CLOSED_MAX_AGE;
        return quote.getRetrievedAt().plus(maxAge).isAfter(Instant.now(clock));
    }

    private QuoteDto toDto(MarketQuote quote) {
        boolean stale = quote.getRetrievedAt().plus(DISPLAY_STALE_AFTER).isBefore(Instant.now(clock));
        return QuoteMapper.toDto(quote, stale);
    }

    private InstrumentListing resolveListing(String exchange, String symbol) {
        return listingRepository
                .findByExchangeCodeIgnoreCaseAndExchangeSymbolIgnoreCase(
                        normalize(exchange), normalize(symbol))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No listing found for symbol " + symbol + " on " + exchange));
    }

    static String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    public static boolean isStaleForDisplay(MarketQuote quote, Instant now) {
        return quote.getRetrievedAt().plus(DISPLAY_STALE_AFTER).isBefore(now);
    }

    public static DataFreshness normalizeFreshness(DataFreshness freshness) {
        return freshness == null ? DataFreshness.DELAYED : freshness;
    }
}
