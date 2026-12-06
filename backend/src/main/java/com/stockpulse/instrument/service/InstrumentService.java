package com.stockpulse.instrument.service;

import com.stockpulse.common.dto.PageResponse;
import com.stockpulse.common.error.ResourceNotFoundException;
import com.stockpulse.instrument.domain.Instrument;
import com.stockpulse.instrument.domain.InstrumentType;
import com.stockpulse.instrument.dto.InstrumentDtos.InstrumentDetail;
import com.stockpulse.instrument.dto.InstrumentDtos.InstrumentSummary;
import com.stockpulse.instrument.mapper.InstrumentMapper;
import com.stockpulse.instrument.repository.InstrumentListingRepository;
import com.stockpulse.instrument.repository.InstrumentRepository;
import com.stockpulse.instrument.repository.InstrumentSpecifications;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InstrumentService {

    private static final int MAX_PAGE_SIZE = 100;

    private final InstrumentRepository instrumentRepository;
    private final InstrumentListingRepository listingRepository;
    private final InstrumentMapper mapper;

    @Transactional(readOnly = true)
    public PageResponse<InstrumentSummary> search(String q, String exchange, String type,
                                                  String sector, int page, int size) {
        InstrumentType instrumentType = parseType(type);
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size),
                Sort.by(Sort.Direction.ASC, "name"));
        Page<Instrument> result = instrumentRepository.findAll(
                InstrumentSpecifications.withFilters(q, exchange, instrumentType, sector), pageable);
        Map<UUID, List<com.stockpulse.instrument.domain.InstrumentListing>> listingsByInstrument =
                listingRepository.findByInstrumentIdIn(
                                result.getContent().stream().map(Instrument::getId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(
                                listing -> listing.getInstrument().getId()));
        Page<InstrumentSummary> summaries = result.map(instrument ->
                mapper.toSummary(instrument,
                        listingsByInstrument.getOrDefault(instrument.getId(), List.of())));
        return PageResponse.from(summaries);
    }

    @Transactional(readOnly = true)
    public InstrumentDetail getBySymbol(String exchangeCode, String symbol) {
        Instrument instrument = instrumentRepository
                .findByExchangeSymbol(exchangeCode.trim().toUpperCase(), symbol.trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No instrument found for symbol " + symbol + " on " + exchangeCode));
        return mapper.toDetail(instrument, List.copyOf(instrument.getListings()));
    }

    @Transactional(readOnly = true)
    public InstrumentDetail getById(String id) {
        Instrument instrument = instrumentRepository.findById(UUID.fromString(id))
                .orElseThrow(() -> new ResourceNotFoundException("Instrument not found: " + id));
        return mapper.toDetail(instrument, List.copyOf(instrument.getListings()));
    }

    private InstrumentType parseType(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        try {
            return InstrumentType.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "Unknown instrument type: " + type + " (use EQUITY, INDEX, ETF or OTHER)");
        }
    }

    private int clampSize(int size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
