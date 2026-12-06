package com.stockpulse.marketdata.controller;

import com.stockpulse.common.api.ApiResponse;
import com.stockpulse.marketdata.dto.MarketDataDtos.IndexQuoteDto;
import com.stockpulse.marketdata.dto.MarketDataDtos.MarketOverviewDto;
import com.stockpulse.marketdata.service.MarketOverviewService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/markets")
@RequiredArgsConstructor
public class MarketController {

    private final MarketOverviewService marketOverviewService;

    @GetMapping("/overview")
    public ApiResponse<MarketOverviewDto> overview() {
        return ApiResponse.ok(marketOverviewService.overview());
    }

    @GetMapping("/indices")
    public ApiResponse<List<IndexQuoteDto>> indices() {
        return ApiResponse.ok(marketOverviewService.indices());
    }
}
