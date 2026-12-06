package com.stockpulse.marketdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockpulse.instrument.domain.Exchange;
import com.stockpulse.instrument.domain.Instrument;
import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.instrument.domain.InstrumentType;
import com.stockpulse.instrument.domain.ListingStatus;
import com.stockpulse.instrument.repository.InstrumentListingRepository;
import com.stockpulse.marketdata.domain.HistoricalPrice;
import com.stockpulse.marketdata.dto.MarketDataDtos.PriceBarDto;
import com.stockpulse.marketdata.provider.MarketDataGateway;
import com.stockpulse.marketdata.provider.MarketDataProvider.PriceBar;
import com.stockpulse.marketdata.repository.HistoricalPriceRepository;
import com.stockpulse.marketdata.service.HistoricalPriceService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HistoricalPriceServiceTest {

    private InstrumentListingRepository listingRepository;
    private HistoricalPriceRepository historyRepository;
    private MarketDataGateway gateway;
    private HistoricalPriceService service;
    private InstrumentListing listing;

    @BeforeEach
    void setUp() {
        listingRepository = mock(InstrumentListingRepository.class);
        historyRepository = mock(HistoricalPriceRepository.class);
        gateway = mock(MarketDataGateway.class);
        service = new HistoricalPriceService(listingRepository, historyRepository, gateway,
                Clock.systemUTC());
        Exchange exchange = Exchange.builder().code("NSE").name("NSE").build();
        Instrument instrument = Instrument.builder()
                .name("Test Company")
                .instrumentType(InstrumentType.EQUITY)
                .build();
        listing = InstrumentListing.builder()
                .instrument(instrument)
                .exchange(exchange)
                .exchangeSymbol("TST")
                .isin("INE000T01019")
                .status(ListingStatus.ACTIVE)
                .build();
        when(listingRepository.findByExchangeCodeIgnoreCaseAndExchangeSymbolIgnoreCase("NSE", "TST"))
                .thenReturn(Optional.of(listing));
        when(historyRepository.findByListingIdAndTradeDateBetweenOrderByTradeDateAsc(
                any(), any(), any())).thenReturn(List.of());
    }

    private PriceBar bar(LocalDate date) {
        return new PriceBar(date, new BigDecimal("100.00"), new BigDecimal("105.00"),
                new BigDecimal("99.00"), new BigDecimal("102.50"), 250_000L,
                new BigDecimal("101.75"));
    }

    @Test
    void backfillsMissingSessionsFromProviderAndPersistsThem() {
        when(gateway.history(listing, LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 9)))
                .thenReturn(new MarketDataGateway.HistoricalResult("MOCK",
                        List.of(bar(LocalDate.of(2026, 1, 5)), bar(LocalDate.of(2026, 1, 6)),
                                bar(LocalDate.of(2026, 1, 7)), bar(LocalDate.of(2026, 1, 8)),
                                bar(LocalDate.of(2026, 1, 9)))));
        when(historyRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        List<PriceBarDto> result = service.getHistory("NSE", "TST",
                LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 9));
        assertThat(result).hasSize(5);
        assertThat(result.get(0).date()).isEqualTo(LocalDate.of(2026, 1, 5));
        assertThat(result.get(0).close()).isEqualByComparingTo(new BigDecimal("102.50"));
        assertThat(result.get(0).provider()).isEqualTo("MOCK");
        verify(historyRepository).saveAll(any());
    }

    @Test
    void weekendOnlyRangeRequestsNoSessions() {
        when(gateway.history(listing, LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 4)))
                .thenReturn(new MarketDataGateway.HistoricalResult("MOCK", List.of()));
        List<PriceBarDto> result = service.getHistory("NSE", "TST",
                LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 4));
        assertThat(result).isEmpty();
    }

    @Test
    void existingBarsAreServedWithoutProviderCall() {
        HistoricalPrice stored = HistoricalPrice.builder()
                .listing(listing)
                .tradeDate(LocalDate.of(2026, 1, 5))
                .openPrice(new BigDecimal("100.00"))
                .highPrice(new BigDecimal("105.00"))
                .lowPrice(new BigDecimal("99.00"))
                .closePrice(new BigDecimal("102.50"))
                .volume(250_000L)
                .providerCode("MOCK")
                .build();
        when(historyRepository.findByListingIdAndTradeDateBetweenOrderByTradeDateAsc(
                any(), any(), any())).thenReturn(List.of(stored));
        List<PriceBarDto> result = service.getHistory("NSE", "TST",
                LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 5));
        assertThat(result).hasSize(1);
        assertThat(result.get(0).close()).isEqualByComparingTo(new BigDecimal("102.50"));
        verify(gateway, never()).history(any(), any(), any());
    }

    @Test
    void rejectsInvertedRange() {
        assertThatThrownBy(() -> service.getHistory("NSE", "TST",
                LocalDate.of(2026, 1, 9), LocalDate.of(2026, 1, 5)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsExcessiveRange() {
        assertThatThrownBy(() -> service.getHistory("NSE", "TST",
                LocalDate.of(2000, 1, 1), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
