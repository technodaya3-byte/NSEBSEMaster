# StockPulse India — Real-Time Stock Market Intelligence Platform

Full-stack platform for NSE/BSE market intelligence: instrument master, real-time/delayed quotes,
financial statements, technical indicators, BUY/SELL/HOLD signal analytics, custom price alerts,
portfolios, watchlists, screener, comparison, and corporate announcements.

> **Disclaimer:** signals produced by this platform are analytical outputs, not guaranteed
> predictions or personalized financial advice.

## Stack

| Layer | Technology |
|---|---|
| Frontend | React 19, TypeScript, Vite, Tailwind CSS 4, TanStack Query, Zustand, React Router, Axios, Lucide |
| Backend | Java 21, Spring Boot 3.5 (Web, Security, Data JPA, Validation, Redis, WebSocket, Actuator), JWT + rotating refresh tokens |
| Data | PostgreSQL 17 (Flyway migrations), Redis 7 |
| Tooling | Maven, Docker Compose, GitHub Actions CI, JUnit 5, Mockito, Testcontainers, Swagger/OpenAPI |

## Repository Layout

```
stockpulse/
├── backend/            Spring Boot service (com.stockpulse.* modules)
├── frontend/           React + Vite app
├── docs/
│   ├── 01-system-architecture.md
│   ├── 02-er-diagram.md
│   ├── 03-phase1-plan.md
│   ├── 04-roadmap.md
│   ├── 05-phase2-notes.md
│   └── 06-phase3-notes.md
├── docker-compose.yml  postgres + redis + backend + frontend
└── .github/workflows/  CI (backend mvn verify, frontend build)
```

## Quick Start

```bash
cp .env.example .env
# generate a strong JWT secret:
openssl rand -base64 48     # paste into .env as SP_JWT_SECRET

docker compose up --build
```

- Frontend: http://localhost:5173
- Backend API: http://localhost:8080/api/v1
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

### Run without Docker (development)

```bash
# prerequisites: JDK 21, Maven, PostgreSQL, Redis
cd backend && mvn spring-boot:run
cd frontend && npm install && npm run dev
```

## Phase 1: Foundation & Authentication

- JWT login with **rotating refresh tokens** (SHA-256 at rest, family-based reuse detection)
- Registration with email verification, forgot/reset password (dev mode prints links to logs)
- RBAC (`USER`, `ADMIN`), BCrypt(12) password hashing, stateless security filter
- Flyway-managed identity schema (`users`, `roles`, `user_roles`, `refresh_tokens`, `email_tokens`)
- Consistent `ApiResponse<T>` envelope, global exception handling, Bean Validation
- React shell: protected routes, auth store, Axios auto-refresh interceptor, dark/light theme tokens
- Unit tests for JWT issuance/validation, refresh rotation, and auth service (see `backend/src/test`)

Full endpoint list and sample payloads: [docs/03-phase1-plan.md](docs/03-phase1-plan.md).

## Phase 2: NSE/BSE Instrument Master
- Official-exchange master file import (admin, multipart CSV) for **NSE and BSE equity masters**
- **ISIN-first deduplication**: one company profile per ISIN; per-exchange symbols live in
  `instrument_listings` with `UNIQUE (instrument_id, exchange_id)` and
  `UNIQUE (exchange_id, exchange_symbol)` guards
- Symbol-owner conflict detection before any write — a symbol already mapped to another ISIN
  is rejected, never silently re-pointed
- Idempotent re-imports (reactivation/status sync instead of duplicate rows)
- Paged, filterable search API (`GET /api/v1/instruments`) with batch-fetched listings
- Admin ingestion history (`ingestion_logs`) with counters, outcome, and duration
- React `/stocks` directory page: debounced search, exchange/type filters, pagination,
  skeleton loaders, empty/error states

Import flow, sample payloads, and dedup tests: [docs/05-phase2-notes.md](docs/05-phase2-notes.md).

## Phase 3: Market Data

- `MarketDataProvider` SPI with retries, fallback provider, and a circuit breaker
- **MOCK provider** (dev/tests): deterministic, always tagged `DELAYED` with a backdated source
  timestamp — mock data can never be presented as live; no financial data is fabricated
- Quotes persisted per listing with provider code, source timestamp, retrieval timestamp and
  `LIVE` / `DELAYED` / `EOD` freshness, plus a display-level staleness flag
- Daily OHLCV history with lazy backfill (weekdays only, capped ~5 years) and 1D–5Y ranges
- Market-hours service (09:15–15:30 IST, configurable holidays) gating a quote refresh
  scheduler that broadcasts to **WebSocket** `/topic/quotes/{exchange}/{symbol}` (STOMP at `/ws`)
- Market overview API: NIFTY/SENSEX cards, top gainers/losers, most active, advances/declines
- React: dashboard market overview + stock detail page with candlestick + volume charts
  (TradingView Lightweight Charts), range selector, freshness badges, live quote updates

Full details and sample payloads: [docs/06-phase3-notes.md](docs/06-phase3-notes.md).

## Market Data Policy

The platform never fabricates "live" prices. All market data flows through a
`MarketDataProvider` SPI (Phase 4): licensed feeds when credentials are configured, and an
explicitly-tagged **MOCK** provider for development/tests. Every quote records provider name,
source timestamp, retrieval timestamp, and freshness (`LIVE` / `DELAYED` / `EOD`).

## Testing

```bash
cd backend  && mvn test        # unit tests (JUnit 5 + Mockito); Testcontainers suite lands in Phase 9
cd frontend && npm run build   # strict TypeScript + production build
```
