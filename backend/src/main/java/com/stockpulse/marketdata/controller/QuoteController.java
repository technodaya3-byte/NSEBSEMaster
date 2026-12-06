package com.stockpulse.marketdata.controller;

import com.stockpulse.common.api.ApiResponse;
import com.stockpulse.marketdata.dto.MarketDataDtos.QuoteDto;
import com.stockpulse.marketdata.service.QuoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/quotes")
@RequiredArgsConstructor
public class QuoteController {

    private final QuoteService quoteService;

    @GetMapping("/{exchange}/{symbol}")
    public ApiResponse<QuoteDto> quote(@PathVariable String exchange,
                                       @PathVariable String symbol,
                                       @RequestParam(defaultValue = "false") boolean forceRefresh) {
        return ApiResponse.ok(quoteService.getQuote(exchange, symbol, forceRefresh));
    }
}
