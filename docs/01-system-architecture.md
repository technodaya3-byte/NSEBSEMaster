# StockPulse India — System Architecture

## 1. High-Level Architecture

```
                     ┌──────────────────────────────────────────────┐
                     │                Client (Browser)               │
                     │  React 19 + TypeScript + Vite + Tailwind CSS  │
                     │  TanStack Query · Zustand · React Router      │
                     └──────────────┬───────────────┬───────────────┘
                            HTTPS /api/v1/*     WebSocket /ws
                                           │
                     ┌─────────────────────▼─────────────────────────┐
                     │           Spring Boot 3.5 (Java 21)           │
                     │  ┌────────────┐ ┌──────────────────────────┐  │
                     │  │ REST API   │ │ WebSocket (STOMP)        │  │
                     │  │ Controllers│ │ live quotes, alerts,     │  │
                     │  │ /api/v1/** │ │ notifications            │  │
                     │  └─────┬──────┘ └────────────▲─────────────┘  │
                     │  ┌─────▼─────────────────────┴─────────────┐  │
                     │  │         Service Layer (modules)          │  │
                     │  │  auth · user · market · instrument ·     │  │
                     │  │  marketdata · company · fundamentals ·   │  │
                     │  │  technicalanalysis · alert · notification│  │
                     │  │  portfolio · watchlist · screener ·      │  │
                     │  │  comparison · news · admin · common      │  │
                     │  └───┬──────────┬──────────┬───────────────┘  │
                     │  ┌───▼───┐ ┌────▼────┐ ┌───▼──────────────┐   │
                     │  │ JPA   │ │ Cache   │ │ MarketData       │   │
                     │  │ Repos │ │ Redis   │ │ Provider SPI     │   │
                     │  └───┬───┘ └────┬────┘ └───┬──────┬───────┘   │
                     └──────┼──────────┼──────────┼──────┼───────────┘
                            │          │          │      │
                 ┌──────────▼───┐  ┌───▼───┐  ┌───▼──────▼────────┐
                 │ PostgreSQL   │  │ Redis │  │ Provider Adapters │
                 │ (Flyway)     │  │ cache │  │ licensed feed ·   │
                 │ normalized   │  │ snaps │  │ EOD provider ·    │
                 │ schema       │  │ hot q │  │ MOCK (dev/tests)  │
                 └──────────────┘  └───────┘  └───────────────────┘
```

## 2. Key Design Decisions

| Decision | Rationale |
|---|---|
| **Company vs Instrument vs Listing** | A *company* is a legal entity identified by ISIN. An *instrument* is a tradable security (equity, index, ETF). An *instrument_listing* binds an instrument to one exchange with exchange-specific symbol/scrip code. This prevents duplicate NSE/BSE profiles — one company, two listings. |
| **Provider SPI (`MarketDataProvider`)** | All market data enters through one interface with adapters (licensed feed, EOD vendor, mock). The mock provider keeps dev/test free of fabricated "live" data claims; every quote carries `provider`, `sourceTimestamp`, `retrievedAt`, and a `freshness` enum (LIVE / DELAYED / EOD). Delayed or end-of-day data is never labelled live. |
| **Read-path caching** | Redis caches quotes (short TTL), market snapshots, and indicator results. Cache keys embed freshness and exchange trading status; after market close the cache serves last-session data explicitly marked EOD. |
| **Async events** | Kafka is introduced when scale requires it (Phase 6+). The alert engine publishes `SignalGenerated` events; notification consumers deliver in-app/push/email with dedup keys. Until then Spring `@Scheduled` + `ApplicationEventPublisher` covers the same contracts so consumers do not change. |
| **DTO boundary** | JPA entities never leave the service layer. Every module exposes DTOs + mappers. A global `@RestControllerAdvice` returns a consistent `ApiResponse<T>` envelope. |
| **JWT + rotating refresh tokens** | Short-lived access JWT (HS512, configurable), opaque refresh token stored hashed in `refresh_tokens` with rotation + reuse detection. BCrypt (strength 12) for passwords. |
| **Alerts are analytics, not advice** | Every signal payload carries a disclaimer field; the UI renders BUY/SELL/HOLD as analytical outputs with strength, triggering indicators, risk/reward and an explanation — never as guaranteed profitable trades. |

## 3. Backend Module Map

```
com.stockpulse
├── StockPulseApplication.java
├── auth/              login, register, refresh rotation, email verify, password reset, JWT
├── user/              profile, preferences, roles (USER, ADMIN)
├── market/            indices overview, breadth, gainers/losers, most active
├── instrument/        company/instrument master, listings, search (NSE + BSE)
├── marketdata/        provider SPI + adapters, quote service, historical series, WebSocket push
├── company/           company profile, ISIN dedup
├── fundamentals/      financial statements, ratios, shareholding
├── technicalanalysis/ SMA/EMA/RSI/MACD/Bollinger/VWAP/ATR/ADX/Stochastic, support/resistance
├── alert/             signal engine (BUY/SELL/HOLD rules) + custom price alerts
├── notification/      in-app, email, push, WebSocket delivery, dedup, acknowledgement
├── portfolio/         portfolios, transactions, P&L analytics
├── watchlist/         multiple watchlists, items, compare
├── screener/          filter DSL, predefined screeners
├── comparison/        up-to-5 company comparison
├── news/              corporate announcements, earnings calendar, news feed
├── admin/             ingestion control, provider config, health
├── common/            ApiResponse, exceptions, mappers, pagination, audit
└── config/            Security, WebSocket, Cache, OpenAPI, CORS, scheduling
```

Each module follows `Controller → Service(Impl) → Repository → Entity`, with `dto/` + `mapper/` at the boundary, and module exceptions handled centrally.

## 4. Market Data Integrity Rules

1. Every `MarketQuote` row stores `provider_name`, `source_timestamp`, `retrieved_at` and `freshness` (LIVE | DELAYED | EOD).
2. During NSE/BSE trading hours (09:15–15:30 IST, exchange holiday calendar respected) licensed-feed quotes may be marked LIVE; anything older than the feed's stated delay window is DELAYED; after close, last-session values are EOD.
3. Every provider call is logged to `ingestion_logs` with outcome, latency and circuit-breaker state. Provider adapters implement retries, rate limiting and circuit breakers with fallback ordering.
4. No fabricated live prices. When no licensed feed is configured the system runs the MOCK provider and every response is explicitly tagged `MOCK` / `SIMULATED`.

## 5. Security Model

- Stateless JWT filter; roles `ROLE_USER`, `ROLE_ADMIN`.
- Refresh token rotation with reuse detection — replaying an already-rotated token revokes the token family.
- CORS restricted to configured frontend origins; WebSocket handshake requires a valid JWT.
- Rate limiting on auth endpoints (Redis-backed, Phase 2+); Bean Validation on all inputs; JPA parameter binding (no string SQL).
- Secrets via environment variables only; no credentials in the repo.

## 6. Deployment Topology

Docker Compose: `frontend` (nginx static + reverse proxy) → `backend` (Spring Boot jar) → `postgres` + `redis`. A Kafka container is added in Phase 6. Health probes via Spring Actuator (`/actuator/health/liveness`, `/actuator/health/readiness`).
