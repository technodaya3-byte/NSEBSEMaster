package com.stockpulse.marketdata.controller;

import com.stockpulse.common.api.ApiResponse;
import com.stockpulse.marketdata.dto.MarketDataDtos.PriceBarDto;
import com.stockpulse.marketdata.service.HistoricalPriceService;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/historical-prices")
@RequiredArgsConstructor
public class HistoricalPriceController {

    private static final Map<String, Long> RANGE_DAYS = Map.of(
            "1D", 5L, "1W", 7L, "1M", 31L, "3M", 92L, "6M", 183L,
            "1Y", 365L, "3Y", 1096L, "5Y", 1827L);

    private final HistoricalPriceService historyService;

    @GetMapping
    public ApiResponse<List<PriceBarDto>> history(
            @RequestParam String exchange,
            @RequestParam String symbol,
            @RequestParam(defaultValue = "3M") String range,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        HistoryWindow window = resolveWindow(range, from, to);
        return ApiResponse.ok(historyService.getHistory(exchange, symbol, window.from(), window.to()));
    }

    private HistoryWindow resolveWindow(String range, String from, String to) {
        if (from != null || to != null) {
            if (from == null || to == null) {
                throw new IllegalArgumentException("Both 'from' and 'to' dates are required");
            }
            return new HistoryWindow(parseDate(from), parseDate(to));
        }
        String key = range.trim().toUpperCase(java.util.Locale.ROOT);
        if (!RANGE_DAYS.containsKey(key)) {
            throw new IllegalArgumentException(
                    "Unsupported range: " + range + " (use 1D, 1W, 1M, 3M, 6M, 1Y, 3Y or 5Y)");
        }
        long days = RANGE_DAYS.get(key);
        LocalDate end = LocalDate.now();
        return new HistoryWindow(end.minusDays(days), end);
    }

    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid date: " + value + " (expected yyyy-MM-dd)");
        }
    }

    private record HistoryWindow(LocalDate from, LocalDate to) {
    }
}
