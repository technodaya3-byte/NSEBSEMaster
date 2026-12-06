package com.stockpulse.marketdata.service;

import com.stockpulse.marketdata.domain.MarketQuote;
import com.stockpulse.marketdata.dto.MarketDataDtos.QuoteDto;
import com.stockpulse.marketdata.repository.MarketQuoteRepository;
import com.stockpulse.marketdata.ws.QuoteBroadcastService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QuoteRefreshScheduler {

    private static final int BATCH_SIZE = 50;

    private final MarketQuoteRepository quoteRepository;
    private final QuoteService quoteService;
    private final QuoteBroadcastService broadcastService;
    private final MarketHoursService marketHoursService;
    private final Clock clock;

    @Value("${app.market.quote-ttl:PT15S}")
    private Duration quoteTtl;

    @Scheduled(fixedDelayString = "${app.market.refresh-interval-ms:15000}")
    public void refreshTrackedQuotes() {
        if (!marketHoursService.isOpen()) {
            return;
        }
        Instant cutoff = Instant.now(clock).minus(quoteTtl);
        List<MarketQuote> stale = quoteRepository.findStale(cutoff, PageRequest.of(0, BATCH_SIZE));
        for (MarketQuote quote : stale) {
            QuoteDto refreshed = quoteService.refreshTracked(quote);
            broadcastService.publish(refreshed);
        }
    }
}
