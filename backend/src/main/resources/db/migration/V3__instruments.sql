CREATE TABLE companies (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    isin       VARCHAR(12) NOT NULL UNIQUE,
    name       VARCHAR(255) NOT NULL,
    sector     VARCHAR(128),
    industry   VARCHAR(128),
    status     VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_companies_name ON companies(name);

CREATE TABLE instruments (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id      UUID REFERENCES companies(id),
    instrument_type VARCHAR(16) NOT NULL,
    name            VARCHAR(255) NOT NULL,
    status          VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_instruments_company ON instruments(company_id);
CREATE INDEX idx_instruments_name ON instruments(name);

CREATE TABLE instrument_listings (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    instrument_id  UUID NOT NULL REFERENCES instruments(id) ON DELETE CASCADE,
    exchange_id    UUID NOT NULL REFERENCES exchanges(id),
    exchange_symbol VARCHAR(32) NOT NULL,
    isin           VARCHAR(12),
    status         VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    listing_date   DATE,
    delisting_date DATE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_listing_instrument_exchange UNIQUE (instrument_id, exchange_id),
    CONSTRAINT uq_listing_exchange_symbol UNIQUE (exchange_id, exchange_symbol)
);
CREATE INDEX idx_listings_symbol ON instrument_listings(exchange_symbol);
CREATE INDEX idx_listings_instrument ON instrument_listings(instrument_id);

CREATE TABLE ingestion_logs (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider_code VARCHAR(32) NOT NULL,
    operation     VARCHAR(64) NOT NULL,
    outcome       VARCHAR(16) NOT NULL,
    latency_ms    INT,
    message       TEXT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ingestion_logs_created ON ingestion_logs(created_at DESC);
