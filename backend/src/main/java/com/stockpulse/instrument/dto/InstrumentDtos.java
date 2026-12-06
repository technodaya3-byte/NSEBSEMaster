package com.stockpulse.instrument.dto;

import java.time.Instant;
import java.util.List;

public final class InstrumentDtos {

    private InstrumentDtos() {
    }

    public record ListingDto(String exchangeCode, String symbol, String status) {
    }

    public record InstrumentSummary(
            String id,
            String name,
            String instrumentType,
            String companyName,
            String isin,
            String sector,
            List<ListingDto> listings
    ) {
    }

    public record InstrumentDetail(
            String id,
            String name,
            String instrumentType,
            String companyName,
            String isin,
            String sector,
            String industry,
            String status,
            List<ListingDto> listings,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record ImportResult(
            String exchange,
            int rowsParsed,
            int companiesCreated,
            int instrumentsCreated,
            int listingsCreated,
            int listingsUpdated,
            int skipped,
            int errors
    ) {
    }
}
