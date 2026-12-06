package com.stockpulse.admin.controller;

import com.stockpulse.admin.dto.IngestionLogDto;
import com.stockpulse.admin.repository.IngestionLogRepository;
import com.stockpulse.common.api.ApiResponse;
import com.stockpulse.common.dto.PageResponse;
import com.stockpulse.instrument.dto.InstrumentDtos.ImportResult;
import com.stockpulse.instrument.service.InstrumentImportService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminInstrumentController {

    private final InstrumentImportService importService;
    private final IngestionLogRepository ingestionLogRepository;

    @PostMapping("/instruments/import")
    public ApiResponse<ImportResult> importEquityMaster(
            @RequestParam("exchange") String exchange,
            @RequestPart("file") MultipartFile file) throws IOException {
        String csv = new String(file.getBytes(), StandardCharsets.UTF_8);
        return ApiResponse.ok(importService.importEquityMaster(exchange, csv));
    }

    @GetMapping("/ingestion/logs")
    public ApiResponse<PageResponse<IngestionLogDto>> ingestionLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var logs = ingestionLogRepository.findAll(PageRequest.of(page, Math.min(size, 100),
                        Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(log -> new IngestionLogDto(log.getProviderCode(), log.getOperation(),
                        log.getOutcome(), log.getLatencyMs(), log.getMessage(), log.getCreatedAt()));
        return ApiResponse.ok(PageResponse.from(logs));
    }
}
