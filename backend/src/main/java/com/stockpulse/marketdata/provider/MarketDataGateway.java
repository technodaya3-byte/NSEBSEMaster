package com.stockpulse.marketdata.provider;

import com.stockpulse.common.error.ServiceUnavailableException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MarketDataGateway {

    private final Map<String, MarketDataProvider> providersByCode = new HashMap<>();
    private final String primaryCode;
    private final String fallbackCode;
    private final int maxAttempts;
    private final long retryBackoffMillis;
    private final int breakerThreshold;
    private final long breakerOpenMillis;
    private final Map<String, BreakerState> breakers = new ConcurrentHashMap<>();

    public MarketDataGateway(List<MarketDataProvider> providers,
            @Value("${app.market.provider:MOCK}") String primaryCode,
            @Value("${app.market.fallback-provider:MOCK}") String fallbackCode,
            @Value("${app.market.provider-attempts:3}") int maxAttempts,
            @Value("${app.market.provider-backoff-millis:200}") long retryBackoffMillis,
            @Value("${app.market.breaker-threshold:5}") int breakerThreshold,
            @Value("${app.market.breaker-open-millis:30000}") long breakerOpenMillis) {
        providers.forEach(provider -> providersByCode.put(provider.code(), provider));
        if (!providersByCode.containsKey(primaryCode)) {
            throw new IllegalStateException("Configured market data provider not registered: " + primaryCode);
        }
        this.primaryCode = primaryCode;
        this.fallbackCode = fallbackCode;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.retryBackoffMillis = Math.max(0, retryBackoffMillis);
        this.breakerThreshold = Math.max(1, breakerThreshold);
        this.breakerOpenMillis = breakerOpenMillis;
    }

    public QuoteResult quote(com.stockpulse.instrument.domain.InstrumentListing listing) {
        return execute(provider -> provider.getQuote(listing),
                (provider, data) -> new QuoteResult(provider.code(), data));
    }

    public HistoricalResult history(com.stockpulse.instrument.domain.InstrumentListing listing,
                                    java.time.LocalDate from, java.time.LocalDate to) {
        return execute(provider -> provider.getHistoricalPrices(listing, from, to),
                (provider, data) -> new HistoricalResult(provider.code(), data));
    }

    public MarketDataGateway.IndexResult indices() {
        return execute(MarketDataProvider::getMarketIndices,
                (provider, data) -> new IndexResult(provider.code(), data));
    }

    private <T, R> R execute(java.util.function.Function<MarketDataProvider, T> call,
                             java.util.function.BiFunction<MarketDataProvider, T, R> wrap) {
        R result = attempt(primaryCode, call, wrap);
        if (result != null) {
            return result;
        }
        if (!fallbackCode.equals(primaryCode)) {
            result = attempt(fallbackCode, call, wrap);
            if (result != null) {
                return result;
            }
        }
        throw new ServiceUnavailableException(
                "No market data provider responded for " + primaryCode);
    }

    private <T, R> R attempt(String code, java.util.function.Function<MarketDataProvider, T> call,
                             java.util.function.BiFunction<MarketDataProvider, T, R> wrap) {
        MarketDataProvider provider = providersByCode.get(code);
        if (provider == null) {
            return null;
        }
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            if (!breakerAllows(code)) {
                return null;
            }
            try {
                T data = call.apply(provider);
                recordSuccess(code);
                return wrap.apply(provider, data);
            } catch (RuntimeException ex) {
                recordFailure(code);
                if (attempt == maxAttempts) {
                    return null;
                }
                if (retryBackoffMillis > 0) {
                    try {
                        Thread.sleep(retryBackoffMillis);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return null;
                    }
                }
            }
        }
        return null;
    }

    private boolean breakerAllows(String code) {
        BreakerState state = breakers.get(code);
        return state == null || state.openedUntil == null || !Instant.now().isBefore(state.openedUntil);
    }

    private void recordSuccess(String code) {
        breakers.remove(code);
    }

    private void recordFailure(String code) {
        breakers.compute(code, (key, state) -> {
            int failures = (state == null ? 0 : state.consecutiveFailures) + 1;
            if (failures >= breakerThreshold) {
                return new BreakerState(0, Instant.now().plusMillis(breakerOpenMillis));
            }
            return new BreakerState(failures, null);
        });
    }

    public record QuoteResult(String providerCode, MarketDataProvider.QuoteData data) {
    }

    public record HistoricalResult(String providerCode, List<MarketDataProvider.PriceBar> bars) {
    }

    public record IndexResult(String providerCode, List<MarketDataProvider.IndexQuote> indices) {
    }

    private record BreakerState(int consecutiveFailures, Instant openedUntil) {
    }
}
