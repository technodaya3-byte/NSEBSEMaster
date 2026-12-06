package com.stockpulse.marketdata.provider;

import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.marketdata.domain.DataFreshness;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MockMarketDataProvider implements MarketDataProvider {

    public static final String CODE = "MOCK";
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final String[] INDEX_CODES =
            {"NIFTY50", "NIFTYBANK", "NIFTYIT", "SENSEX", "NIFTYMIDCAP", "NIFTYSMALLCAP"};
    private static final String[] INDEX_NAMES =
            {"NIFTY 50", "NIFTY BANK", "NIFTY IT", "SENSEX", "NIFTY MIDCAP 100", "NIFTY SMALLCAP 100"};
    private static final BigDecimal[] INDEX_BASE = {
            new BigDecimal("24800.00"), new BigDecimal("51200.00"), new BigDecimal("39500.00"),
            new BigDecimal("81500.00"), new BigDecimal("56400.00"), new BigDecimal("18200.00")};

    private final Clock clock;
    private final int sourceDelayMinutes;

    public MockMarketDataProvider(Clock clock,
            @Value("${app.market.mock-source-delay-minutes:5}") int sourceDelayMinutes) {
        this.clock = clock;
        this.sourceDelayMinutes = sourceDelayMinutes;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public QuoteData getQuote(InstrumentListing listing) {
        LocalDate session = todayIst();
        long daySeed = seed(listing) + session.toEpochDay();
        java.util.Random random = randomFor(daySeed);
        BigDecimal previousClose = basePrice(listing);
        BigDecimal changeFactor = BigDecimal.valueOf((random.nextDouble() - 0.5) * 0.10);
        BigDecimal ltp = previousClose.add(previousClose.multiply(changeFactor))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal open = previousClose.add(previousClose.multiply(
                        BigDecimal.valueOf((random.nextDouble() - 0.5) * 0.02)))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal high = ltp.max(open).max(previousClose)
                .multiply(BigDecimal.valueOf(1 + random.nextDouble() * 0.01))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal low = ltp.min(open).min(previousClose)
                .multiply(BigDecimal.valueOf(1 - random.nextDouble() * 0.01))
                .setScale(2, RoundingMode.HALF_UP);
        long volume = 50_000L + (Math.abs(daySeed) % 4_950_000L);
        BigDecimal turnover = ltp.multiply(BigDecimal.valueOf(volume));
        BigDecimal vwap = high.add(low).add(ltp).divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
        BigDecimal bid = ltp.subtract(new BigDecimal("0.05"));
        BigDecimal ask = ltp.add(new BigDecimal("0.05"));
        return new QuoteData(listing, ltp, previousClose, open, high, low, volume,
                turnover, vwap, bid, ask, "MOCK_SESSION", DataFreshness.DELAYED,
                Instant.now(clock).minus(Duration.ofMinutes(sourceDelayMinutes)));
    }

    @Override
    public List<PriceBar> getHistoricalPrices(InstrumentListing listing, LocalDate from, LocalDate to) {
        java.util.Random random = randomFor(seed(listing));
        BigDecimal current = basePrice(listing);
        List<LocalDate> sessions = sessionsBetween(from, to);
        BigDecimal[] closes = new BigDecimal[sessions.size()];
        for (int i = closes.length - 1; i >= 0; i--) {
            closes[i] = current;
            current = current.divide(BigDecimal.valueOf(1 + (random.nextDouble() - 0.48) * 0.03),
                    2, RoundingMode.HALF_UP);
        }
        java.util.Random volumeRandom = randomFor(seed(listing) + 7L);
        List<PriceBar> bars = new ArrayList<>(sessions.size());
        for (int i = 0; i < sessions.size(); i++) {
            BigDecimal close = closes[i];
            BigDecimal open = i == 0
                    ? close.multiply(BigDecimal.valueOf(0.995)).setScale(2, RoundingMode.HALF_UP)
                    : closes[i - 1].multiply(BigDecimal.valueOf(1 + (volumeRandom.nextDouble() - 0.5) * 0.01))
                            .setScale(2, RoundingMode.HALF_UP);
            BigDecimal high = open.max(close).multiply(BigDecimal.valueOf(1 + volumeRandom.nextDouble() * 0.015))
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal low = open.min(close).multiply(BigDecimal.valueOf(1 - volumeRandom.nextDouble() * 0.015))
                    .setScale(2, RoundingMode.HALF_UP);
            long volume = 100_000L + (long) (volumeRandom.nextDouble() * 4_900_000L);
            BigDecimal vwap = high.add(low).add(close).divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
            bars.add(new PriceBar(sessions.get(i), open, high, low, close, volume, vwap));
        }
        return bars;
    }

    @Override
    public List<IndexQuote> getMarketIndices() {
        long daySeed = Instant.now(clock).atZone(IST).toLocalDate().toEpochDay();
        java.util.Random random = randomFor(daySeed);
        List<IndexQuote> indices = new ArrayList<>(INDEX_CODES.length);
        for (int i = 0; i < INDEX_CODES.length; i++) {
            BigDecimal base = INDEX_BASE[i];
            BigDecimal change = base.multiply(BigDecimal.valueOf((random.nextDouble() - 0.45) * 0.02))
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal value = base.add(change);
            BigDecimal changePercent = change.divide(base, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
            indices.add(new IndexQuote(INDEX_CODES[i], INDEX_NAMES[i], value, change, changePercent));
        }
        return indices;
    }

    public long seed(InstrumentListing listing) {
        String symbol = listing.getExchangeSymbol();
        String isin = listing.getIsin() == null ? "" : listing.getIsin();
        return 31L * symbol.toLowerCase().hashCode() + isin.hashCode();
    }

    public BigDecimal basePrice(InstrumentListing listing) {
        long seed = Math.abs(seed(listing));
        return BigDecimal.valueOf(50 + (seed % 4950)).setScale(2, RoundingMode.HALF_UP);
    }

    private LocalDate todayIst() {
        return Instant.now(clock).atZone(IST).toLocalDate();
    }

    private List<LocalDate> sessionsBetween(LocalDate from, LocalDate to) {
        List<LocalDate> sessions = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            if (date.getDayOfWeek().getValue() <= 5) {
                sessions.add(date);
            }
        }
        return sessions;
    }

    private static java.util.Random randomFor(long seed) {
        return new java.util.Random(seed);
    }
}
