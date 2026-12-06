package com.stockpulse.marketdata.service;

import com.stockpulse.marketdata.dto.MarketDataDtos.BreadthDto;
import com.stockpulse.marketdata.dto.MarketDataDtos.IndexQuoteDto;
import com.stockpulse.marketdata.dto.MarketDataDtos.MarketOverviewDto;
import com.stockpulse.marketdata.dto.MarketDataDtos.QuoteDto;
import com.stockpulse.marketdata.domain.MarketQuote;
import com.stockpulse.marketdata.provider.MarketDataGateway;
import com.stockpulse.marketdata.repository.MarketQuoteRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MarketOverviewService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final int TOP_N = 5;

    private final MarketQuoteRepository quoteRepository;
    private final MarketDataGateway gateway;
    private final MarketHoursService marketHoursService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public MarketOverviewDto overview() {
        Instant now = Instant.now(clock);
        MarketDataGateway.IndexResult indexResult = gateway.indices();
        List<IndexQuoteDto> indices = indexResult.indices().stream()
                .map(index -> new IndexQuoteDto(index.code(), index.name(), index.value(),
                        index.change(), index.changePercent(), indexResult.providerCode(),
                        com.stockpulse.marketdata.domain.DataFreshness.DELAYED))
                .toList();
        List<QuoteDto> gainers = quoteRepository.findTopGainers(PageRequest.of(0, TOP_N)).stream()
                .map(this::toDto)
                .toList();
        List<QuoteDto> losers = quoteRepository.findTopLosers(PageRequest.of(0, TOP_N)).stream()
                .map(this::toDto)
                .toList();
        List<QuoteDto> mostActive = quoteRepository.findMostActive(PageRequest.of(0, TOP_N)).stream()
                .map(this::toDto)
                .toList();
        long advances = quoteRepository.countByChangeAmountGreaterThan(ZERO);
        long declines = quoteRepository.countByChangeAmountLessThan(ZERO);
        long total = quoteRepository.count();
        BreadthDto breadth = new BreadthDto(advances, declines, Math.max(0, total - advances - declines));
        return new MarketOverviewDto(marketHoursService.status().name(), indices,
                gainers, losers, mostActive, breadth, now);
    }

    @Transactional(readOnly = true)
    public List<IndexQuoteDto> indices() {
        MarketDataGateway.IndexResult result = gateway.indices();
        return result.indices().stream()
                .map(index -> new IndexQuoteDto(index.code(), index.name(), index.value(),
                        index.change(), index.changePercent(), result.providerCode(),
                        com.stockpulse.marketdata.domain.DataFreshness.DELAYED))
                .toList();
    }

    private QuoteDto toDto(MarketQuote quote) {
        return QuoteMapper.toDto(quote,
                QuoteService.isStaleForDisplay(quote, Instant.now(clock)));
    }
}
