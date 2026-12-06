package com.stockpulse.instrument.service;

import com.stockpulse.admin.domain.IngestionLog;
import com.stockpulse.admin.repository.IngestionLogRepository;
import com.stockpulse.instrument.domain.Company;
import com.stockpulse.instrument.domain.Exchange;
import com.stockpulse.instrument.domain.Instrument;
import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.instrument.domain.InstrumentType;
import com.stockpulse.instrument.domain.ListingStatus;
import com.stockpulse.instrument.dto.InstrumentDtos.ImportResult;
import com.stockpulse.instrument.repository.CompanyRepository;
import com.stockpulse.instrument.repository.ExchangeRepository;
import com.stockpulse.instrument.repository.InstrumentListingRepository;
import com.stockpulse.instrument.repository.InstrumentRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Imports the official listed-equity master file of one exchange. Resolution order is
 * ISIN-first: company by ISIN, then its equity instrument, then the exchange listing.
 * Importing the NSE and BSE masters for the same security therefore yields one company
 * with two listings, and a symbol reused by a different company is rejected as a conflict
 * before anything is written.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InstrumentImportService {

    private final ExchangeMasterCsvParser parser;
    private final ExchangeRepository exchangeRepository;
    private final CompanyRepository companyRepository;
    private final InstrumentRepository instrumentRepository;
    private final InstrumentListingRepository listingRepository;
    private final IngestionLogRepository ingestionLogRepository;

    @Transactional
    public ImportResult importEquityMaster(String exchangeCode, String csvContent) {
        long start = System.currentTimeMillis();
        Exchange exchange = exchangeRepository.findByCodeIgnoreCase(exchangeCode)
                .orElseThrow(() -> new IllegalArgumentException("Unknown exchange: " + exchangeCode));

        List<ExchangeMasterCsvParser.Row> rows = parser.parse(csvContent);
        int companiesCreated = 0;
        int instrumentsCreated = 0;
        int listingsCreated = 0;
        int listingsUpdated = 0;
        int conflicts = 0;

        for (ExchangeMasterCsvParser.Row row : rows) {
            try {
                Optional<InstrumentListing> symbolOwner =
                        listingRepository.findByExchangeCodeIgnoreCaseAndExchangeSymbolIgnoreCase(
                                exchange.getCode(), row.symbol());

                if (symbolOwner.isPresent()
                        && !belongsToSameCompany(symbolOwner.get(), row.isin())) {
                    log.warn("Import conflict: symbol {} on {} belongs to another instrument",
                            row.symbol(), exchange.getCode());
                    conflicts++;
                    continue;
                }

                if (symbolOwner.isPresent()) {
                    InstrumentListing listing = symbolOwner.get();
                    boolean changed = false;
                    if (listing.getStatus() != ListingStatus.ACTIVE) {
                        listing.setStatus(ListingStatus.ACTIVE);
                        listing.setDelistingDate(null);
                        changed = true;
                    }
                    if (!listing.getIsin().equals(row.isin())) {
                        listing.setIsin(row.isin());
                        changed = true;
                    }
                    if (changed) {
                        listingsUpdated++;
                    }
                    continue;
                }

                CompanyResolution companyResolution = findOrCreateCompany(row);
                if (companyResolution.created()) {
                    companiesCreated++;
                }
                Company company = companyResolution.company();

                InstrumentResolution instrumentResolution =
                        findOrCreateEquityInstrument(company, row);
                if (instrumentResolution.created()) {
                    instrumentsCreated++;
                }
                Instrument instrument = instrumentResolution.instrument();

                Optional<InstrumentListing> listingForInstrument =
                        listingRepository.findByInstrumentIdAndExchangeId(
                                instrument.getId(), exchange.getId());
                if (listingForInstrument.isPresent()) {
                    InstrumentListing listing = listingForInstrument.get();
                    if (!listing.getExchangeSymbol().equals(row.symbol())) {
                        listing.setExchangeSymbol(row.symbol());
                        listingsUpdated++;
                    }
                    if (listing.getStatus() != ListingStatus.ACTIVE) {
                        listing.setStatus(ListingStatus.ACTIVE);
                        listing.setDelistingDate(null);
                        listingsUpdated++;
                    }
                } else {
                    listingRepository.save(InstrumentListing.builder()
                            .instrument(instrument)
                            .exchange(exchange)
                            .exchangeSymbol(row.symbol())
                            .isin(row.isin())
                            .status(ListingStatus.ACTIVE)
                            .build());
                    listingsCreated++;
                }
            } catch (Exception ex) {
                log.warn("Import error for row {}: {}", row.symbol(), ex.getMessage());
                conflicts++;
            }
        }

        ImportResult result = new ImportResult(exchange.getCode(), rows.size(), companiesCreated,
                instrumentsCreated, listingsCreated, listingsUpdated, 0, conflicts);
        long latency = System.currentTimeMillis() - start;
        ingestionLogRepository.save(IngestionLog.builder()
                .providerCode(exchange.getCode() + "_MASTER_FILE")
                .operation("IMPORT_EQUITY_MASTER")
                .outcome(conflicts == 0 ? "OK" : "PARTIAL")
                .latencyMs((int) latency)
                .message(("parsed=%d companiesCreated=%d instrumentsCreated=%d "
                        + "listingsCreated=%d listingsUpdated=%d conflicts=%d")
                        .formatted(rows.size(), companiesCreated, instrumentsCreated,
                                listingsCreated, listingsUpdated, conflicts))
                .build());
        return result;
    }

    private boolean belongsToSameCompany(InstrumentListing listing, String isin) {
        return listing.getInstrument().getCompany() != null
                && isin.equals(listing.getInstrument().getCompany().getIsin());
    }

    private record CompanyResolution(Company company, boolean created) {
    }

    private record InstrumentResolution(Instrument instrument, boolean created) {
    }

    private CompanyResolution findOrCreateCompany(ExchangeMasterCsvParser.Row row) {
        Optional<Company> existing = companyRepository.findByIsin(row.isin());
        if (existing.isPresent()) {
            return new CompanyResolution(existing.get(), false);
        }
        Company created = companyRepository.save(Company.builder()
                .isin(row.isin())
                .name(row.name())
                .status(ListingStatus.ACTIVE)
                .build());
        return new CompanyResolution(created, true);
    }

    private InstrumentResolution findOrCreateEquityInstrument(Company company,
                                                              ExchangeMasterCsvParser.Row row) {
        Optional<Instrument> existing = instrumentRepository
                .findByCompanyIdAndInstrumentType(company.getId(), InstrumentType.EQUITY);
        if (existing.isPresent()) {
            return new InstrumentResolution(existing.get(), false);
        }
        Instrument created = instrumentRepository.save(Instrument.builder()
                .company(company)
                .instrumentType(InstrumentType.EQUITY)
                .name(row.name())
                .status(ListingStatus.ACTIVE)
                .build());
        return new InstrumentResolution(created, true);
    }
}
