# StockPulse India — Database ER Diagram

Normalized PostgreSQL schema. ISIN identifies the company; exchange-specific symbols live in `instrument_listings`, so one company listed on both NSE and BSE has **one** `companies` row and two listings.

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : grants
    users ||--o{ refresh_tokens : owns
    users ||--o{ watchlists : creates
    users ||--o{ portfolios : owns
    users ||--o{ price_alerts : defines
    users ||--o{ notifications : receives
    users ||--o{ signal_alert_configs : configures

    exchanges ||--o{ instrument_listings : hosts
    companies ||--|| instruments : "issues (1:1 for equities)"
    companies ||--o{ financial_statements : reports
    companies ||--o{ financial_metrics : has
    companies ||--o{ corporate_announcements : files

    instruments ||--o{ instrument_listings : listed_as
    instruments ||--o{ historical_prices : "has series"
    instruments ||--o{ market_quotes : "latest quote"
    instruments ||--o{ technical_indicators : "computed for"
    instruments ||--o{ watchlist_items : watched_as
    instruments ||--o{ portfolio_transactions : traded_as
    instruments ||--o{ price_alerts : alerted_on
    instruments ||--o{ signal_alert_configs : evaluated
    instruments ||--o{ comparison_items : compared

    watchlists ||--o{ watchlist_items : contains
    portfolios ||--o{ portfolio_transactions : records
    data_providers ||--o{ ingestion_logs : produces
    data_providers ||--o{ market_quotes : supplies
    signal_alert_configs ||--o{ signal_alerts : generates

    companies {
        uuid id PK
        varchar isin UK "12-char ISIN, global company identity"
        varchar name
        varchar sector
        varchar industry
        varchar status "ACTIVE | SUSPENDED | DELISTED"
        timestamptz created_at
        timestamptz updated_at
    }
    exchanges {
        uuid id PK
        varchar code UK "NSE | BSE"
        varchar name
        varchar timezone
    }
    instruments {
        uuid id PK
        uuid company_id FK "nullable for indices"
        varchar instrument_type "EQUITY | INDEX | ETF | OTHER"
        varchar name
        varchar status "ACTIVE | DELISTED"
        timestamptz created_at
        timestamptz updated_at
    }
    instrument_listings {
        uuid id PK
        uuid instrument_id FK
        uuid exchange_id FK
        varchar exchange_symbol "NSE symbol / BSE scrip code"
        varchar isin
        varchar status "ACTIVE | SUSPENDED | DELISTED"
        date listing_date
        date delisting_date
        unique(instrument_id, exchange_id)
        unique(exchange_id, exchange_symbol)
    }
    market_quotes {
        uuid id PK
        uuid instrument_id FK
        numeric ltp
        numeric prev_close
        numeric change
        numeric change_pct
        numeric day_high
        numeric day_low
        numeric open
        numeric vwap
        bigint volume
        numeric turnover
        numeric bid_price
        numeric ask_price
        varchar freshness "LIVE | DELAYED | EOD"
        varchar provider_name
        timestamptz source_timestamp
        timestamptz retrieved_at
    }
    historical_prices {
        uuid id PK
        uuid instrument_id FK
        date trade_date
        varchar interval "1D | 1W | 1M"
        numeric open
        numeric high
        numeric low
        numeric close
        bigint volume
        numeric turnover
        unique(instrument_id, trade_date, interval)
    }
    financial_statements {
        uuid id PK
        uuid company_id FK
        varchar statement_type "INCOME | BALANCE | CASHFLOW"
        varchar period_type "ANNUAL | QUARTERLY"
        varchar period_end
        jsonb line_items
        varchar source_name
        varchar source_period_label
        timestamptz retrieved_at
    }
    financial_metrics {
        uuid id PK
        uuid company_id FK
        varchar metric_key "PE | PB | ROE | ROCE | D2E ..."
        numeric value
        varchar period_label
        varchar source_name
    }
    technical_indicators {
        uuid id PK
        uuid instrument_id FK
        varchar indicator_key "SMA_50 | RSI_14 | MACD ..."
        date calc_date
        numeric value
        jsonb extra
        unique(instrument_id, indicator_key, calc_date)
    }
    watchlists ||--o{ watchlist_items : contains
    watchlists {
        uuid id PK
        uuid user_id FK
        varchar name
        boolean is_default
    }
    watchlist_items {
        uuid id PK
        uuid watchlist_id FK
        uuid instrument_id FK
        unique(watchlist_id, instrument_id)
    }
    portfolios {
        uuid id PK
        uuid user_id FK
        varchar name
        varchar base_currency "INR"
        boolean is_default
    }
    portfolio_transactions {
        uuid id PK
        uuid portfolio_id FK
        uuid instrument_id FK
        varchar txn_type "BUY | SELL"
        numeric quantity
        numeric price
        date txn_date
        jsonb charges
    }
    price_alerts {
        uuid id PK
        uuid user_id FK
        uuid instrument_id FK
        varchar alert_type "PRICE_ABOVE | PRICE_BELOW | PCT_CHANGE | VOLUME | RSI | MACD_CROSS | WEEK52_HIGH | WEEK52_LOW | TARGET | STOP_LOSS"
        jsonb condition
        varchar status "ACTIVE | PAUSED | TRIGGERED | EXPIRED"
        timestamptz last_triggered_at
    }
    signal_alert_configs {
        uuid id PK
        uuid user_id FK
        uuid instrument_id FK
        varchar strategy_key
        varchar timeframe "1D | 1W"
        varchar frequency "REALTIME | HOURLY | DAILY"
        boolean enabled
    }
    signal_alerts {
        uuid id PK
        uuid config_id FK
        uuid instrument_id FK
        varchar signal "BUY | SELL | HOLD"
        varchar strength "WEAK | MODERATE | STRONG"
        numeric price_at_signal
        jsonb indicators
        numeric entry_low
        numeric entry_high
        numeric stop_loss
        numeric target_1
        numeric target_2
        numeric risk_reward
        text explanation
        varchar dedup_key UK
        timestamptz created_at
    }
    notifications {
        uuid id PK
        uuid user_id FK
        varchar channel "IN_APP | EMAIL | PUSH"
        varchar title
        text body
        boolean read
        boolean acknowledged
        varchar dedup_key
    }
    corporate_announcements {
        uuid id PK
        uuid company_id FK
        varchar category "RESULT | DIVIDEND | SPLIT | BONUS | RIGHTS | MNA | HOLDING | OTHER"
        varchar title
        text body
        varchar source_url
        timestamptz published_at
        varchar source_name
    }
    data_providers {
        uuid id PK
        varchar code UK "MOCK | LICENSED_FEED | EOD_VENDOR"
        varchar name
        boolean enabled
        int rate_limit_per_min
    }
    ingestion_logs {
        uuid id PK
        uuid provider_id FK
        varchar operation
        varchar outcome "OK | ERROR | RATE_LIMITED | CIRCUIT_OPEN"
        int latency_ms
        text message
        timestamptz created_at
    }
```

## Conventions

- All primary keys are `UUID` (`gen_random_uuid()`), all timestamps `TIMESTAMPTZ` in UTC.
- Monetary/price columns are `NUMERIC(19,4)`; ratios `NUMERIC(12,4)`; volumes `BIGINT`.
- Every table carries `created_at` / `updated_at` audit columns; `updated_at` maintained by JPA auditing or DB trigger.
- Duplicate-prevention invariants:
  - `companies.isin` unique → one company across both exchanges.
  - `instrument_listings` unique on `(instrument_id, exchange_id)` and `(exchange_id, exchange_symbol)` → no double-listing drift, no symbol collisions within an exchange.
- Hot access paths indexed: quotes by `(instrument_id, retrieved_at DESC)`, historical by `(instrument_id, interval, trade_date DESC)`, instruments by symbol/ISIN trigram search, alerts by `(status, next_check_at)`.
