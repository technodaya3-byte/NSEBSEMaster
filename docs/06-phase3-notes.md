# Phase 3 — Market Data

## Architecture & Design Decisions

- **Provider SPI** (`marketdata/provider/MarketDataProvider`): `getQuote`, `getHistoricalPrices`,
  `getMarketIndices` (fundamentals + announcements methods land in Phases 4/8 with licensed
  adapters). Every payload carries provenance: provider code, source timestamp, freshness.
- **MOCK provider**: deterministic, seeded from symbol + ISIN + trading day — same inputs give
  the same numbers within a session, so tests and demos are reproducible. It is *always* tagged
  `DELAYED` with `tradingStatus=MOCK_SESSION` and its source timestamp is backdated, so mock
  data can never be mistaken for a live feed. No financial-statement data is fabricated; the
  fundamentals methods are absent until a licensed provider is configured.
- **Gateway** (`MarketDataGateway`): retry with configurable attempts/backoff, automatic
  fallback to a secondary provider, and a per-provider in-memory circuit breaker (failure
  threshold + open window). All parameters are env-tunable.
- **Freshness policy**: quotes are stored with `LIVE`/`DELAYED`/`EOD` plus provider code,
  source timestamp, and retrieval timestamp. The API also returns a display-level `stale` flag
  (quote older than 15 minutes). While the market is open, cached quotes older than
  `app.market.quote-ttl` (15 s default) are refreshed; after close, a cached quote is usable
  for 12 hours and is never relabeled live.
- **Market hours** (`MarketHoursService`): NSE/BSE session 09:15–15:30 IST, Mon–Fri, with a
  configurable holiday list (`app.market.holidays`, comma-separated ISO dates). Status is
  `PRE_OPEN` / `OPEN` / `CLOSED` and gates the background refresher.
- **Persistence**: `market_quotes` (one current row per listing, unique constraint) and
  `historical_prices` (one row per listing + trade date, unique constraint). Historical
  backfill happens lazily on first request per range, weekdays only, capped at ~5 years.
- **Real-time delivery**: STOMP over WebSocket at `/ws` (native WS, no SockJS). Refreshed
  quotes broadcast to `/topic/quotes/{exchange}/{symbol}`. Optional JWT auth at handshake via
  `?token=` — anonymous clients can subscribe to public quote topics; user-specific topics
  arrive with the notification system in Phase 6.
- **Scheduler** (`QuoteRefreshScheduler`): every 15 s while the market is open, up to 50 stale
  tracked quotes are refreshed and broadcast.

## Migrations

- `V4__market_data.sql` — `market_quotes`, `historical_prices` with unique constraints,
  CHECK on freshness, and indexes on `change_percent`, `volume`, `retrieved_at`.

## API Endpoints (public reads)

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/quotes/{exchange}/{symbol}?forceRefresh=` | Latest quote with provenance |
| GET | `/api/v1/historical-prices?exchange=&symbol=&range=1D..5Y` or `from`/`to` | Daily OHLCV bars |
| GET | `/api/v1/markets/overview` | Indices, gainers, losers, most active, breadth, market status |
| GET | `/api/v1/markets/indices` | Reference indices only |
| WS  | `/ws` → subscribe `/topic/quotes/{exchange}/{symbol}` | Live quote updates |

## Sample Requests & Responses

### Quote

```
GET /api/v1/quotes/NSE/INFY
```

```json
{
  "success": true,
  "data": {
    "exchange": "NSE", "symbol": "INFY", "companyName": "Infosys Limited",
    "ltp": 1650.50, "previousClose": 1620.00, "change": 30.50, "changePercent": 1.8827,
    "open": 1625.00, "high": 1660.00, "low": 1615.00, "volume": 1200000,
    "turnover": 1980600000.00, "vwap": 1650.00, "bid": 1650.45, "ask": 1650.55,
    "tradingStatus": "MOCK_SESSION", "freshness": "DELAYED", "provider": "MOCK",
    "sourceTimestamp": "provider-time-minus-5min", "retrievedAt": "now", "stale": false
  },
  "timestamp": "now"
}
```

### History

```
GET /api/v1/historical-prices?exchange=NSE&symbol=INFY&range=1M
```

```json
{
  "success": true,
  "data": [
    { "date": "2026-01-05", "open": 1618.20, "high": 1631.00, "low": 1605.55,
      "close": 1627.40, "volume": 1875000, "vwap": 1621.20, "provider": "MOCK" }
  ]
}
```

Unsupported range → HTTP 400: `"Unsupported range: 2M (use 1D, 1W, 1M, 3M, 6M, 1Y, 3Y or 5Y)"`.

### Market overview

```
GET /api/v1/markets/overview
```

```json
{
  "success": true,
  "data": {
    "marketStatus": "OPEN",
    "indices": [
      { "code": "NIFTY50", "name": "NIFTY 50", "value": 24871.35, "change": 71.35,
        "changePercent": 0.2877, "provider": "MOCK", "freshness": "DELAYED" }
    ],
    "topGainers": [],
    "topLosers": [],
    "mostActive": [],
    "breadth": { "advances": 0, "declines": 0, "unchanged": 0 },
    "asOf": "now"
  }
}
```

Gainers/losers/most-active/breadth are computed from stored quotes, so they populate as
listings are quoted (first REST hit or the scheduler).

### WebSocket

```js
const client = new Client({ brokerURL: 'ws://localhost:8080/ws', reconnectDelay: 5000 });
client.onConnect = () => client.subscribe('/topic/quotes/NSE/INFY',
  (msg) => console.log(JSON.parse(msg.body)));
client.activate();
```

## Configuration

| Env | Default | Meaning |
|---|---|---|
| `SP_MARKET_PROVIDER` | `MOCK` | Primary provider code (registered `MarketDataProvider` bean) |
| `SP_MARKET_FALLBACK_PROVIDER` | `MOCK` | Fallback after retries exhaust |
| `SP_MARKET_ATTEMPTS` / `SP_MARKET_BACKOFF_MS` | `3` / `200` | Retry policy |
| `SP_MARKET_BREAKER_THRESHOLD` / `_OPEN_MS` | `5` / `30000` | Circuit breaker |
| `SP_MARKET_QUOTE_TTL` | `PT15S` | Quote freshness window while market is open |
| `SP_MARKET_REFRESH_MS` | `15000` | Scheduler interval |
| `SP_MARKET_HOLIDAYS` | empty | Comma-separated holiday dates (yyyy-MM-dd) |

## Tests (12 new, 51 total)

- `MockMarketDataProviderTest` — deterministic quotes, `DELAYED` tagging, weekday-only sorted
  unique historical bars, six reference indices.
- `MarketDataGatewayTest` — retry then fallback, recovery inside retry budget, circuit-breaker
  short-circuit, unknown primary provider rejection, historical delegation.
- `QuoteServiceTest` — fresh cache served without provider call, stale quote refetched and
  persisted, force-refresh bypass, unknown symbol 404, change/percent derivation.
- `HistoricalPriceServiceTest` — backfill persistence, weekday filtering, DB-only serving
  without provider call, inverted/excessive range rejection.
- `MarketHoursServiceTest` — open session, weekend, pre-open, post-close, holiday calendar.
