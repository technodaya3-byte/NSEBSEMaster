package com.stockpulse.marketdata.service;

import com.stockpulse.instrument.domain.Instrument;
import com.stockpulse.instrument.domain.InstrumentListing;
import com.stockpulse.marketdata.domain.MarketQuote;
import com.stockpulse.marketdata.dto.MarketDataDtos.QuoteDto;

final class QuoteMapper {

    private QuoteMapper() {
    }

    static QuoteDto toDto(MarketQuote quote, boolean stale) {
        InstrumentListing listing = quote.getListing();
        Instrument instrument = listing.getInstrument();
        return new QuoteDto(
                listing.getExchange().getCode(),
                listing.getExchangeSymbol(),
                instrument.getName(),
                listing.getIsin(),
                quote.getLastTradedPrice(),
                quote.getPreviousClose(),
                quote.getChangeAmount(),
                quote.getChangePercent(),
                quote.getOpenPrice(),
                quote.getDayHigh(),
                quote.getDayLow(),
                quote.getVolume(),
                quote.getTurnover(),
                quote.getVwap(),
                quote.getBidPrice(),
                quote.getAskPrice(),
                quote.getTradingStatus(),
                quote.getFreshness(),
                quote.getProviderCode(),
                quote.getSourceTimestamp(),
                quote.getRetrievedAt(),
                stale);
    }
}
