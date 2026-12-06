package com.stockpulse.marketdata.service;

import com.stockpulse.common.error.ResourceNotFoundException;
import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.instrument.repository.InstrumentListingRepository;
import com.stockpulse.marketdata.domain.HistoricalPrice;
import com.stockpulse.marketdata.dto.MarketDataDtos.PriceBarDto;
import com.stockpulse.marketdata.provider.MarketDataGateway;
import com.stockpulse.marketdata.provider.MarketDataProvider.PriceBar;
import com.stockpulse.marketdata.repository.HistoricalPriceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class HistoricalPriceService {

    private static final int MAX_SESSIONS = 1300;
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final InstrumentListingRepository listingRepository;
    private final HistoricalPriceRepository historyRepository;
    private final MarketDataGateway gateway;
    private final Clock clock;

    @Transactional
    public List<PriceBarDto> getHistory(String exchange, String symbol,
                                        LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("'from' date must not be after 'to' date");
        }
        if (from.plusDays((long) MAX_SESSIONS * 2).isBefore(to)) {
            throw new IllegalArgumentException(
                    "Requested range exceeds the supported history window of about 5 years");
        }
        InstrumentListing listing = listingRepository
                .findByExchangeCodeIgnoreCaseAndExchangeSymbolIgnoreCase(
                        normalize(exchange), normalize(symbol))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No listing found for symbol " + symbol + " on " + exchange));
        List<HistoricalPrice> existing = historyRepository
                .findByListingIdAndTradeDateBetweenOrderByTradeDateAsc(listing.getId(), from, to);
        Map<LocalDate, HistoricalPrice> byDate = existing.stream()
                .collect(Collectors.toMap(HistoricalPrice::getTradeDate, Function.identity(),
                        (first, second) -> first));
        Set<LocalDate> missing = missingSessions(listing, from, to, byDate);
        if (!missing.isEmpty()) {
            backfill(listing, from, to, missing, byDate);
        }
        return byDate.values().stream()
                .sorted(java.util.Comparator.comparing(HistoricalPrice::getTradeDate))
                .map(HistoricalPriceService::toDto)
                .toList();
    }

    private Set<LocalDate> missingSessions(InstrumentListing listing, LocalDate from, LocalDate to,
                                           Map<LocalDate, HistoricalPrice> byDate) {
        Set<LocalDate> missing = new HashSet<>();
        for (LocalDate date = from; !date.isAfter(to) && missing.size() < MAX_SESSIONS;
                date = date.plusDays(1)) {
            if (date.getDayOfWeek().getValue() <= 5 && !byDate.containsKey(date)) {
                missing.add(date);
            }
        }
        return missing;
    }

    private void backfill(InstrumentListing listing, LocalDate from, LocalDate to,
                          Set<LocalDate> missing, Map<LocalDate, HistoricalPrice> byDate) {
        MarketDataGateway.HistoricalResult result = gateway.history(listing, from, to);
        Instant retrievedAt = Instant.now(clock);
        List<HistoricalPrice> toSave = new ArrayList<>();
        for (PriceBar bar : result.bars()) {
            if (!missing.contains(bar.tradeDate())) {
                continue;
            }
            toSave.add(HistoricalPrice.builder()
                    .listing(listing)
                    .tradeDate(bar.tradeDate())
                    .openPrice(bar.openPrice())
                    .highPrice(bar.highPrice())
                    .lowPrice(bar.lowPrice())
                    .closePrice(bar.closePrice())
                    .volume(bar.volume())
                    .vwap(bar.vwap())
                    .providerCode(result.providerCode())
                    .sourceTimestamp(bar.tradeDate()
                            .atTime(LocalTime.of(15, 30))
                            .atZone(IST)
                            .toInstant())
                    .retrievedAt(retrievedAt)
                    .build());
        }
        historyRepository.saveAll(toSave);
        toSave.forEach(price -> byDate.put(price.getTradeDate(), price));
    }

    private static PriceBarDto toDto(HistoricalPrice price) {
        return new PriceBarDto(price.getTradeDate(), price.getOpenPrice(), price.getHighPrice(),
                price.getLowPrice(), price.getClosePrice(), price.getVolume(), price.getVwap(),
                price.getProviderCode());
    }

    private static String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }
}
