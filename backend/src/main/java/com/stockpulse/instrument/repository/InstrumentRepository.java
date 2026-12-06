package com.stockpulse.instrument.repository;

import com.stockpulse.instrument.domain.Instrument;
import com.stockpulse.instrument.domain.InstrumentType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InstrumentRepository extends JpaRepository<Instrument, UUID>,
        JpaSpecificationExecutor<Instrument> {

    @Query("""
            select i from Instrument i
            left join fetch i.company
            left join InstrumentListing l on l.instrument = i and l.exchange.code = :exchangeCode
            where l.exchangeSymbol = :symbol
            """)
    Optional<Instrument> findByExchangeSymbol(@Param("exchangeCode") String exchangeCode,
                                              @Param("symbol") String symbol);

    Optional<Instrument> findByCompanyIdAndInstrumentType(UUID companyId,
                                                          InstrumentType instrumentType);
}
