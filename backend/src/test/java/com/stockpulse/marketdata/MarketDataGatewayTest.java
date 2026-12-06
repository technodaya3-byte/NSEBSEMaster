package com.stockpulse.marketdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stockpulse.common.error.ServiceUnavailableException;
import com.stockpulse.marketdata.provider.MarketDataGateway;
import com.stockpulse.marketdata.provider.MarketDataProvider;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MarketDataGatewayTest {

    private static final MarketDataProvider.IndexQuote INDEX =
            new MarketDataProvider.IndexQuote("NIFTY50", "NIFTY 50",
                    new BigDecimal("24800.00"), new BigDecimal("100.00"),
                    new BigDecimal("0.40"));

    private static class StubProvider implements MarketDataProvider {

        private final String code;
        private final int failuresBeforeSuccess;
        int calls;

        StubProvider(String code, int failuresBeforeSuccess) {
            this.code = code;
            this.failuresBeforeSuccess = failuresBeforeSuccess;
        }

        @Override
        public String code() {
            return code;
        }

        @Override
        public QuoteData getQuote(com.stockpulse.instrument.domain.InstrumentListing listing) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<PriceBar> getHistoricalPrices(
                com.stockpulse.instrument.domain.InstrumentListing listing,
                LocalDate from, LocalDate to) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<IndexQuote> getMarketIndices() {
            calls++;
            if (calls <= failuresBeforeSuccess) {
                throw new IllegalStateException("provider down");
            }
            return List.of(INDEX);
        }
    }

    private MarketDataGateway gateway(MarketDataProvider primary, MarketDataProvider fallback) {
        return new MarketDataGateway(List.of(primary, fallback), primary.code(), fallback.code(),
                2, 0, 3, 60_000L);
    }

    @Test
    void retriesPrimaryThenFallsBackToSecondary() {
        StubProvider flaky = new StubProvider("FLAKY", 99);
        StubProvider mock = new StubProvider("MOCK", 0);
        MarketDataGateway marketDataGateway = gateway(flaky, mock);
        MarketDataGateway.IndexResult result = marketDataGateway.indices();
        assertThat(result.providerCode()).isEqualTo("MOCK");
        assertThat(result.indices()).hasSize(1);
        assertThat(flaky.calls).isEqualTo(2);
        assertThat(mock.calls).isEqualTo(1);
    }

    @Test
    void returnsPrimaryResultWhenItRecoversWithinRetryBudget() {
        StubProvider flaky = new StubProvider("FLAKY", 1);
        StubProvider mock = new StubProvider("MOCK", 0);
        MarketDataGateway.IndexResult result = gateway(flaky, mock).indices();
        assertThat(result.providerCode()).isEqualTo("FLAKY");
        assertThat(mock.calls).isZero();
    }

    @Test
    void throwsServiceUnavailableWhenAllProvidersExhausted() {
        StubProvider primary = new StubProvider("PRIMARY", 99);
        MarketDataGateway broken = new MarketDataGateway(List.of(primary), "PRIMARY", "PRIMARY",
                2, 0, 100, 60_000L);
        assertThatThrownBy(broken::indices).isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void circuitBreakerShortCircuitsAfterRepeatedFailures() {
        StubProvider primary = new StubProvider("PRIMARY", 99);
        StubProvider fallback = new StubProvider("MOCK", 0);
        MarketDataGateway gw = new MarketDataGateway(List.of(primary, fallback), "PRIMARY", "MOCK",
                1, 0, 2, 60_000L);
        for (int i = 0; i < 4; i++) {
            gw.indices();
        }
        assertThat(primary.calls).isEqualTo(2);
        assertThat(fallback.calls).isEqualTo(4);
    }

    @Test
    void rejectsUnknownPrimaryProvider() {
        StubProvider mock = new StubProvider("MOCK", 0);
        assertThatThrownBy(() -> new MarketDataGateway(List.of(mock), "MISSING", "MOCK", 1, 0, 3, 1000))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void historicalDelegationReturnsProviderBars() {
        StubProvider primary = new StubProvider("PRIMARY", 0) {
            @Override
            public List<MarketDataProvider.PriceBar> getHistoricalPrices(
                    com.stockpulse.instrument.domain.InstrumentListing listing,
                    LocalDate from, LocalDate to) {
                calls++;
                return List.of(new MarketDataProvider.PriceBar(from,
                        BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE, 1L, BigDecimal.ONE));
            }
        };
        MarketDataGateway.HistoricalResult result =
                gateway(primary, primary).history(null, LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 5));
        assertThat(result.providerCode()).isEqualTo("PRIMARY");
        assertThat(result.bars()).hasSize(1);
    }
}
