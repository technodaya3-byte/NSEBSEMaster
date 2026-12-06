package com.stockpulse.instrument.controller;

import com.stockpulse.common.api.ApiResponse;
import com.stockpulse.common.dto.PageResponse;
import com.stockpulse.instrument.dto.InstrumentDtos.InstrumentDetail;
import com.stockpulse.instrument.dto.InstrumentDtos.InstrumentSummary;
import com.stockpulse.instrument.service.InstrumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/instruments")
@RequiredArgsConstructor
public class InstrumentController {

    private final InstrumentService instrumentService;

    @GetMapping
    public ApiResponse<PageResponse<InstrumentSummary>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String exchange,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String sector,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(instrumentService.search(q, exchange, type, sector, page, size));
    }

    @GetMapping("/by-symbol")
    public ApiResponse<InstrumentDetail> bySymbol(
            @RequestParam String exchange,
            @RequestParam String symbol) {
        return ApiResponse.ok(instrumentService.getBySymbol(exchange, symbol));
    }

    @GetMapping("/{id}")
    public ApiResponse<InstrumentDetail> get(@PathVariable String id) {
        return ApiResponse.ok(instrumentService.getById(id));
    }
}
