CREATE TABLE market_quotes (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    instrument_listing_id UUID NOT NULL REFERENCES instrument_listings(id) ON DELETE CASCADE,
    last_traded_price     NUMERIC(19,4) NOT NULL,
    previous_close        NUMERIC(19,4),
    open_price            NUMERIC(19,4),
    day_high              NUMERIC(19,4),
    day_low               NUMERIC(19,4),
    volume                BIGINT NOT NULL DEFAULT 0,
    turnover              NUMERIC(19,2),
    vwap                  NUMERIC(19,4),
    bid_price             NUMERIC(19,4),
    ask_price             NUMERIC(19,4),
    change_amount         NUMERIC(19,4),
    change_percent        NUMERIC(9,4),
    trading_status        VARCHAR(24),
    freshness             VARCHAR(8) NOT NULL,
    provider_code         VARCHAR(32) NOT NULL,
    source_timestamp      TIMESTAMPTZ,
    retrieved_at          TIMESTAMPTZ NOT NULL,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_quote_listing UNIQUE (instrument_listing_id),
    CONSTRAINT ck_quote_freshness CHECK (freshness IN ('LIVE', 'DELAYED', 'EOD'))
);

CREATE INDEX idx_quotes_change_percent ON market_quotes(change_percent);
CREATE INDEX idx_quotes_volume ON market_quotes(volume);
CREATE INDEX idx_quotes_retrieved_at ON market_quotes(retrieved_at);

CREATE TABLE historical_prices (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    instrument_listing_id UUID NOT NULL REFERENCES instrument_listings(id) ON DELETE CASCADE,
    trade_date            DATE NOT NULL,
    open_price            NUMERIC(19,4) NOT NULL,
    high_price            NUMERIC(19,4) NOT NULL,
    low_price             NUMERIC(19,4) NOT NULL,
    close_price           NUMERIC(19,4) NOT NULL,
    volume                BIGINT NOT NULL DEFAULT 0,
    vwap                  NUMERIC(19,4),
    provider_code         VARCHAR(32) NOT NULL,
    source_timestamp      TIMESTAMPTZ,
    retrieved_at          TIMESTAMPTZ NOT NULL,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_historical_listing_date UNIQUE (instrument_listing_id, trade_date)
);

CREATE INDEX idx_historical_listing_date ON historical_prices(instrument_listing_id, trade_date);
