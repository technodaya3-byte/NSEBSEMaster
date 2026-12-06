package com.stockpulse.instrument;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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
import com.stockpulse.instrument.service.ExchangeMasterCsvParser;
import com.stockpulse.instrument.service.InstrumentImportService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InstrumentImportServiceTest {

    @Mock
    private ExchangeRepository exchangeRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private InstrumentRepository instrumentRepository;

    @Mock
    private InstrumentListingRepository listingRepository;

    @Mock
    private IngestionLogRepository ingestionLogRepository;

    private Exchange nse;
    private Exchange bse;

    private Map<String, Company> companiesByIsin;
    private Map<String, Instrument> instrumentsByListingKey;
    private Map<UUID, Instrument> equityInstrumentsByCompany;
    private List<InstrumentListing> listings;
    private AtomicLong ids;

    private InstrumentImportService service;

    @BeforeEach
    void setUp() {
        nse = Exchange.builder().id(UUID.randomUUID()).code("NSE").name("NSE").build();
        bse = Exchange.builder().id(UUID.randomUUID()).code("BSE").name("BSE").build();
        when(exchangeRepository.findByCodeIgnoreCase("NSE")).thenReturn(Optional.of(nse));
        when(exchangeRepository.findByCodeIgnoreCase("BSE")).thenReturn(Optional.of(bse));

        companiesByIsin = new HashMap<>();
        instrumentsByListingKey = new HashMap<>();
        equityInstrumentsByCompany = new HashMap<>();
        listings = new ArrayList<>();
        ids = new AtomicLong();

        when(companyRepository.save(any())).thenAnswer(invocation -> {
            Company company = invocation.getArgument(0);
            if (company.getId() == null) {
                company.setId(UUID.randomUUID());
            }
            companiesByIsin.put(company.getIsin(), company);
            return company;
        });
        when(companyRepository.findByIsin(any())).thenAnswer(
                invocation -> Optional.ofNullable(companiesByIsin.get(invocation.getArgument(0, String.class))));

        when(instrumentRepository.save(any())).thenAnswer(invocation -> {
            Instrument instrument = invocation.getArgument(0);
            if (instrument.getId() == null) {
                instrument.setId(UUID.randomUUID());
            }
            if (instrument.getCompany() != null) {
                equityInstrumentsByCompany.put(instrument.getCompany().getId(), instrument);
            }
            return instrument;
        });
        when(instrumentRepository.findByExchangeSymbol(any(), any())).thenAnswer(invocation -> {
            String exchangeCode = invocation.getArgument(0);
            String symbol = invocation.getArgument(1);
            return Optional.ofNullable(instrumentsByListingKey.get(exchangeCode + ":" + symbol));
        });
        when(instrumentRepository.findByCompanyIdAndInstrumentType(any(), any()))
                .thenAnswer(invocation -> Optional.ofNullable(
                        equityInstrumentsByCompany.get((UUID) invocation.getArgument(0))));

        when(listingRepository.save(any())).thenAnswer(invocation -> {
            InstrumentListing listing = invocation.getArgument(0);
            if (listing.getId() == null) {
                listing.setId(UUID.randomUUID());
            }
            listings.add(listing);
            instrumentsByListingKey.put(
                    listing.getExchange().getCode() + ":" + listing.getExchangeSymbol(),
                    listing.getInstrument());
            return listing;
        });
        when(listingRepository.findByInstrumentIdAndExchangeId(any(), any())).thenAnswer(invocation -> {
            UUID instrumentId = invocation.getArgument(0);
            UUID exchangeId = invocation.getArgument(1);
            return listings.stream()
                    .filter(listing -> listing.getInstrument().getId().equals(instrumentId)
                            && listing.getExchange().getId().equals(exchangeId))
                    .findFirst();
        });
        when(listingRepository.findByExchangeCodeIgnoreCaseAndExchangeSymbolIgnoreCase(any(), any()))
                .thenAnswer(invocation -> {
                    String exchangeCode = invocation.getArgument(0);
                    String symbol = invocation.getArgument(1);
                    return listings.stream()
                            .filter(listing -> listing.getExchange().getCode().equals(exchangeCode)
                                    && listing.getExchangeSymbol().equals(symbol))
                            .findFirst();
                });

        service = new InstrumentImportService(new ExchangeMasterCsvParser(), exchangeRepository,
                companyRepository, instrumentRepository, listingRepository, ingestionLogRepository);
    }

    private static final String NSE_CSV = """
            SYMBOL,NAME OF COMPANY,SERIES,ISIN NUMBER
            RELIANCE,"Reliance Industries, Limited",EQ,INE002A01018
            TCS,Tata Consultancy Services Limited,EQ,INE467B01029
            """;

    private static final String BSE_CSV = """
            SC_CODE,SC_NAME,SC_TYPE,SC_ISIN
            500325,RELIANCE INDUSTRIES LTD,EQ,INE002A01018
            532540,TATA CONSULTANCY SERV LTDS,EQ,INE467B01029
            """;

    @Test
    void sameIsinAcrossExchangesYieldsOneCompanyWithTwoListings() {
        service.importEquityMaster("NSE", NSE_CSV);
        service.importEquityMaster("BSE", BSE_CSV);

        assertThat(companiesByIsin).hasSize(2);
        assertThat(listings).hasSize(4);
        String relianceIsin = "INE002A01018";
        long relianceListings = listings.stream()
                .filter(listing -> relianceIsin.equals(listing.getIsin()))
                .count();
        assertThat(relianceListings).isEqualTo(2);
        assertThat(instrumentsByListingKey).containsKeys("NSE:RELIANCE", "BSE:500325");
    }

    @Test
    void reimportingSameFileIsIdempotent() {
        ImportResult first = service.importEquityMaster("NSE", NSE_CSV);
        ImportResult second = service.importEquityMaster("NSE", NSE_CSV);

        assertThat(first.companiesCreated()).isEqualTo(2);
        assertThat(second.companiesCreated()).isZero();
        assertThat(second.listingsCreated()).isZero();
        assertThat(companiesByIsin).hasSize(2);
        assertThat(listings).hasSize(2);
    }

    @Test
    void symbolOwnedByAnotherInstrumentIsRejected() {
        service.importEquityMaster("NSE", NSE_CSV);
        String conflictingCsv = """
                SYMBOL,NAME OF COMPANY,SERIES,ISIN NUMBER
                RELIANCE,Some Other Company Ltd,EQ,INE999Z01019
                """;
        ImportResult result = service.importEquityMaster("NSE", conflictingCsv);

        assertThat(result.errors()).isEqualTo(1);
        assertThat(companiesByIsin).hasSize(2);
    }

    @Test
    void unknownExchangeIsRejected() {
        assertThatThrownBy(() -> service.importEquityMaster("OTC", NSE_CSV))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown exchange");
    }

    @Test
    void importWritesIngestionLog() {
        service.importEquityMaster("NSE", NSE_CSV);
        org.mockito.Mockito.verify(ingestionLogRepository).save(any(IngestionLog.class));
    }

    @Test
    void importedListingsAreActiveEquity() {
        service.importEquityMaster("NSE", NSE_CSV);
        assertThat(listings).allSatisfy(listing -> {
            assertThat(listing.getStatus()).isEqualTo(ListingStatus.ACTIVE);
            assertThat(listing.getInstrument().getInstrumentType()).isEqualTo(InstrumentType.EQUITY);
        });
    }
}
