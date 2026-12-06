package com.stockpulse.marketdata.domain;

import com.stockpulse.instrument.domain.InstrumentListing;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "market_quotes", uniqueConstraints = {
        @UniqueConstraint(name = "uq_quote_listing", columnNames = "instrument_listing_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MarketQuote {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instrument_listing_id", nullable = false)
    private InstrumentListing listing;

    @Column(name = "last_traded_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal lastTradedPrice;

    @Column(name = "previous_close", precision = 19, scale = 4)
    private BigDecimal previousClose;

    @Column(name = "open_price", precision = 19, scale = 4)
    private BigDecimal openPrice;

    @Column(name = "day_high", precision = 19, scale = 4)
    private BigDecimal dayHigh;

    @Column(name = "day_low", precision = 19, scale = 4)
    private BigDecimal dayLow;

    @Column(nullable = false)
    private long volume;

    @Column(precision = 19, scale = 2)
    private BigDecimal turnover;

    @Column(precision = 19, scale = 4)
    private BigDecimal vwap;

    @Column(name = "bid_price", precision = 19, scale = 4)
    private BigDecimal bidPrice;

    @Column(name = "ask_price", precision = 19, scale = 4)
    private BigDecimal askPrice;

    @Column(name = "change_amount", precision = 19, scale = 4)
    private BigDecimal changeAmount;

    @Column(name = "change_percent", precision = 9, scale = 4)
    private BigDecimal changePercent;

    @Column(name = "trading_status", length = 24)
    private String tradingStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private DataFreshness freshness;

    @Column(name = "provider_code", nullable = false, length = 32)
    private String providerCode;

    @Column(name = "source_timestamp")
    private Instant sourceTimestamp;

    @Column(name = "retrieved_at", nullable = false)
    private Instant retrievedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
