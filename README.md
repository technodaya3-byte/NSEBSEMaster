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
│   └── 04-roadmap.md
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

## Phase 1 (current): Foundation & Authentication

- JWT login with **rotating refresh tokens** (SHA-256 at rest, family-based reuse detection)
- Registration with email verification, forgot/reset password (dev mode prints links to logs)
- RBAC (`USER`, `ADMIN`), BCrypt(12) password hashing, stateless security filter
- Flyway-managed identity schema (`users`, `roles`, `user_roles`, `refresh_tokens`, `email_tokens`)
- Consistent `ApiResponse<T>` envelope, global exception handling, Bean Validation
- React shell: protected routes, auth store, Axios auto-refresh interceptor, dark/light theme tokens
- Unit tests for JWT issuance/validation, refresh rotation, and auth service (see `backend/src/test`)

Full endpoint list and sample payloads: [docs/03-phase1-plan.md](docs/03-phase1-plan.md).

## Market Data Policy

The platform never fabricates "live" prices. All market data flows through a
`MarketDataProvider` SPI (Phase 2–3): licensed feeds when credentials are configured, and an
explicitly-tagged **MOCK** provider for development/tests. Every quote records provider name,
source timestamp, retrieval timestamp, and freshness (`LIVE` / `DELAYED` / `EOD`).

## Testing

```bash
cd backend  && mvn test        # unit tests (JUnit 5 + Mockito); Testcontainers suite lands in Phase 9
cd frontend && npm run build   # strict TypeScript + production build
```
