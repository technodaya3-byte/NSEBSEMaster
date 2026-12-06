package com.stockpulse.instrument.mapper;

import com.stockpulse.instrument.domain.Instrument;
import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.instrument.dto.InstrumentDtos.InstrumentDetail;
import com.stockpulse.instrument.dto.InstrumentDtos.InstrumentSummary;
import com.stockpulse.instrument.dto.InstrumentDtos.ListingDto;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class InstrumentMapper {

    public InstrumentSummary toSummary(Instrument instrument, List<InstrumentListing> listings) {
        return new InstrumentSummary(
                instrument.getId().toString(),
                instrument.getName(),
                instrument.getInstrumentType().name(),
                instrument.getCompany() != null ? instrument.getCompany().getName() : null,
                instrument.getCompany() != null ? instrument.getCompany().getIsin() : null,
                instrument.getCompany() != null ? instrument.getCompany().getSector() : null,
                toListingDtos(listings));
    }

    public InstrumentDetail toDetail(Instrument instrument, List<InstrumentListing> listings) {
        return new InstrumentDetail(
                instrument.getId().toString(),
                instrument.getName(),
                instrument.getInstrumentType().name(),
                instrument.getCompany() != null ? instrument.getCompany().getName() : null,
                instrument.getCompany() != null ? instrument.getCompany().getIsin() : null,
                instrument.getCompany() != null ? instrument.getCompany().getSector() : null,
                instrument.getCompany() != null ? instrument.getCompany().getIndustry() : null,
                instrument.getStatus().name(),
                toListingDtos(listings),
                instrument.getCreatedAt(),
                instrument.getUpdatedAt());
    }

    public List<ListingDto> toListingDtos(List<InstrumentListing> listings) {
        return listings.stream()
                .sorted(Comparator.comparing(listing -> listing.getExchange().getCode()))
                .map(listing -> new ListingDto(
                        listing.getExchange().getCode(),
                        listing.getExchangeSymbol(),
                        listing.getStatus().name()))
                .toList();
    }
}
