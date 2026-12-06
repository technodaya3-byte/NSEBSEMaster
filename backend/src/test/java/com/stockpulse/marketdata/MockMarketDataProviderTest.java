package com.stockpulse.marketdata;

import static org.assertj.core.api.Assertions.assertThat;

import com.stockpulse.instrument.domain.Exchange;
import com.stockpulse.instrument.domain.Instrument;
import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.instrument.domain.InstrumentType;
import com.stockpulse.instrument.domain.ListingStatus;
import com.stockpulse.marketdata.domain.DataFreshness;
import com.stockpulse.marketdata.provider.MarketDataProvider.IndexQuote;
import com.stockpulse.marketdata.provider.MarketDataProvider.PriceBar;
import com.stockpulse.marketdata.provider.MarketDataProvider.QuoteData;
import com.stockpulse.marketdata.provider.MockMarketDataProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class MockMarketDataProviderTest {

    private final MockMarketDataProvider provider =
            new MockMarketDataProvider(Clock.systemUTC(), 5);

    private InstrumentListing listing(String symbol, String isin) {
        Exchange exchange = Exchange.builder().code("NSE").name("NSE").build();
        Instrument instrument = Instrument.builder()
                .name("Test Company")
                .instrumentType(InstrumentType.EQUITY)
                .build();
        return InstrumentListing.builder()
                .instrument(instrument)
                .exchange(exchange)
                .exchangeSymbol(symbol)
                .isin(isin)
                .status(ListingStatus.ACTIVE)
                .build();
    }

    @Test
    void quoteIsDeterministicForSameSymbolAndSession() {
        InstrumentListing infy = listing("INFY", "INE009A01021");
        QuoteData first = provider.getQuote(infy);
        QuoteData second = provider.getQuote(infy);
        assertThat(first.lastTradedPrice()).isEqualByComparingTo(second.lastTradedPrice());
        assertThat(first.volume()).isEqualTo(second.volume());
    }

    @Test
    void quoteIsTaggedDelayedWithProviderSourceTimestamp() {
        Instant before = Instant.now();
        QuoteData quote = provider.getQuote(listing("TCS", "INE467B01029"));
        assertThat(quote.freshness()).isEqualTo(DataFreshness.DELAYED);
        assertThat(quote.tradingStatus()).contains("MOCK");
        assertThat(quote.sourceTimestamp()).isBefore(before);
    }

    @Test
    void differentIsinsProduceDifferentBasePrices() {
        assertThat(provider.basePrice(listing("AAA", "INE000A01011")))
                .isNotEqualByComparingTo(provider.basePrice(listing("BBB", "INE000B01022")));
    }

    @Test
    void historicalBarsAreWeekdaySessionsOnlyAndSorted() {
        List<PriceBar> bars = provider.getHistoricalPrices(listing("RELIANCE", "INE002A01018"),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));
        assertThat(bars).isNotEmpty();
        assertThat(bars).extracting(PriceBar::tradeDate).isSorted().doesNotHaveDuplicates();
        assertThat(bars).allSatisfy(bar ->
                assertThat(bar.tradeDate().getDayOfWeek().getValue()).isLessThanOrEqualTo(5));
        assertThat(bars).allSatisfy(bar -> {
            assertThat(bar.highPrice()).isGreaterThanOrEqualTo(bar.lowPrice());
            assertThat(bar.closePrice()).isPositive();
            assertThat(bar.volume()).isPositive();
        });
        assertThat(new HashSet<>(bars).size()).isEqualTo(bars.size());
    }

    @Test
    void marketIndicesCoverTheSixReferenceIndices() {
        List<IndexQuote> indices = provider.getMarketIndices();
        assertThat(indices).hasSize(6);
        assertThat(indices).extracting(IndexQuote::code)
                .containsExactly("NIFTY50", "NIFTYBANK", "NIFTYIT", "SENSEX", "NIFTYMIDCAP", "NIFTYSMALLCAP");
        assertThat(indices).allSatisfy(index -> {
            assertThat(index.value()).isPositive();
            assertThat(index.name()).isNotBlank();
        });
    }

    @Test
    void providerCodeIsMock() {
        assertThat(provider.code()).isEqualTo("MOCK");
    }
}
