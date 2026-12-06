package com.stockpulse.marketdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockpulse.common.error.ResourceNotFoundException;
import com.stockpulse.instrument.domain.Exchange;
import com.stockpulse.instrument.domain.Instrument;
import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.instrument.domain.InstrumentType;
import com.stockpulse.instrument.domain.ListingStatus;
import com.stockpulse.instrument.repository.InstrumentListingRepository;
import com.stockpulse.marketdata.domain.DataFreshness;
import com.stockpulse.marketdata.domain.MarketQuote;
import com.stockpulse.marketdata.dto.MarketDataDtos.QuoteDto;
import com.stockpulse.marketdata.provider.MarketDataGateway;
import com.stockpulse.marketdata.provider.MarketDataProvider.QuoteData;
import com.stockpulse.marketdata.repository.MarketQuoteRepository;
import com.stockpulse.marketdata.service.MarketHoursService;
import com.stockpulse.marketdata.service.QuoteService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QuoteServiceTest {

    private InstrumentListingRepository listingRepository;
    private MarketQuoteRepository quoteRepository;
    private MarketDataGateway gateway;
    private QuoteService quoteService;
    private InstrumentListing listing;

    @BeforeEach
    void setUp() {
        listingRepository = mock(InstrumentListingRepository.class);
        quoteRepository = mock(MarketQuoteRepository.class);
        gateway = mock(MarketDataGateway.class);
        MarketHoursService alwaysOpen = new MarketHoursService(Clock.systemUTC(), "") {
            @Override
            public boolean isOpen() {
                return true;
            }
        };
        quoteService = new QuoteService(listingRepository, quoteRepository, gateway, alwaysOpen,
                Clock.systemUTC());
        org.springframework.test.util.ReflectionTestUtils.setField(quoteService, "quoteTtl",
                Duration.ofSeconds(15));
        Exchange exchange = Exchange.builder().code("NSE").name("NSE").build();
        Instrument instrument = Instrument.builder()
                .name("Infosys Limited")
                .instrumentType(InstrumentType.EQUITY)
                .build();
        listing = InstrumentListing.builder()
                .instrument(instrument)
                .exchange(exchange)
                .exchangeSymbol("INFY")
                .isin("INE009A01021")
                .status(ListingStatus.ACTIVE)
                .build();
        when(listingRepository.findByExchangeCodeIgnoreCaseAndExchangeSymbolIgnoreCase("NSE", "INFY"))
                .thenReturn(Optional.of(listing));
    }

    private MarketDataGateway.QuoteResult providerResult() {
        QuoteData data = new QuoteData(listing, new BigDecimal("1650.50"), new BigDecimal("1620.00"),
                new BigDecimal("1625.00"), new BigDecimal("1660.00"), new BigDecimal("1615.00"),
                1_200_000L, new BigDecimal("1980600000.00"), new BigDecimal("1650.00"),
                new BigDecimal("1650.45"), new BigDecimal("1650.55"), "NORMAL",
                DataFreshness.DELAYED, Instant.now().minus(Duration.ofMinutes(5)));
        return new MarketDataGateway.QuoteResult("MOCK", data);
    }

    private MarketQuote cachedQuote(Instant retrievedAt) {
        MarketQuote quote = MarketQuote.builder()
                .listing(listing)
                .lastTradedPrice(new BigDecimal("1640.00"))
                .previousClose(new BigDecimal("1620.00"))
                .volume(1_000_000L)
                .freshness(DataFreshness.DELAYED)
                .providerCode("MOCK")
                .retrievedAt(retrievedAt)
                .build();
        return quote;
    }

    @Test
    void returnsCachedQuoteWithoutCallingProviderWhenFresh() {
        Instant now = Instant.now();
        when(quoteRepository.findByListingId(listing.getId()))
                .thenReturn(Optional.of(cachedQuote(now)));
        QuoteDto dto = quoteService.getQuote("NSE", "INFY", false);
        assertThat(dto.ltp()).isEqualByComparingTo(new BigDecimal("1640.00"));
        assertThat(dto.stale()).isFalse();
        verify(gateway, never()).quote(any());
    }

    @Test
    void fetchesFromProviderWhenCachedQuoteIsStale() {
        when(quoteRepository.findByListingId(listing.getId()))
                .thenReturn(Optional.of(cachedQuote(Instant.now().minus(Duration.ofHours(2)))))
                .thenReturn(Optional.of(cachedQuote(Instant.now().minus(Duration.ofHours(2)))));
        when(gateway.quote(listing)).thenReturn(providerResult());
        when(quoteRepository.save(any(MarketQuote.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        QuoteDto dto = quoteService.getQuote("NSE", "INFY", false);
        verify(gateway).quote(listing);
        assertThat(dto.ltp()).isEqualByComparingTo(new BigDecimal("1650.50"));
        assertThat(dto.change()).isEqualByComparingTo(new BigDecimal("30.50"));
        assertThat(dto.provider()).isEqualTo("MOCK");
        assertThat(dto.freshness()).isEqualTo(DataFreshness.DELAYED);
        assertThat(dto.stale()).isFalse();
    }

    @Test
    void forceRefreshBypassesFreshCache() {
        when(quoteRepository.findByListingId(listing.getId()))
                .thenReturn(Optional.of(cachedQuote(Instant.now())));
        when(gateway.quote(listing)).thenReturn(providerResult());
        when(quoteRepository.save(any(MarketQuote.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        QuoteDto dto = quoteService.getQuote("NSE", "INFY", true);
        verify(gateway).quote(listing);
        assertThat(dto.ltp()).isEqualByComparingTo(new BigDecimal("1650.50"));
    }

    @Test
    void unknownSymbolIsRejected() {
        when(listingRepository.findByExchangeCodeIgnoreCaseAndExchangeSymbolIgnoreCase("NSE", "NOPE"))
                .thenReturn(Optional.empty());
        assertThatThrownBy(() -> quoteService.getQuote("NSE", "NOPE", false))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void percentChangeIsDerivedFromPreviousClose() {
        when(quoteRepository.findByListingId(listing.getId()))
                .thenReturn(Optional.empty());
        when(gateway.quote(listing)).thenReturn(providerResult());
        when(quoteRepository.save(any(MarketQuote.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        QuoteDto dto = quoteService.getQuote("NSE", "INFY", false);
        assertThat(dto.changePercent()).isEqualByComparingTo(new BigDecimal("1.8827"));
    }
}
