# Delivery Roadmap

| Phase | Deliverables | Status |
|---|---|---|
| 1 | Architecture docs, ER diagram, repo scaffold, Docker Compose, PostgreSQL/Redis, JWT auth + RBAC, React shell | ✅ Done |
| 2 | NSE/BSE instrument master ingestion (ISIN-dedup), listings, search/pagination, admin ingestion controls | ✅ Done |
| 3 | MarketDataProvider SPI + mock/licensed adapters, quotes, historical series, market dashboard, WebSocket quotes | ✅ Done |
| 4 | Financial statements, fundamental ratios, shareholding, company analysis pages | ⬜ |
| 5 | Technical indicator engine (SMA/EMA/RSI/MACD/BB/VWAP/ATR/ADX/Stochastic), chart overlays, screener | ⬜ |
| 6 | Alert engine (BUY/SELL/HOLD rules), custom price alerts, notification delivery (in-app/email/push/WS), dedup; Kafka when scale requires | ⬜ |
| 7 | Portfolios, transactions, P&L analytics; multiple watchlists | ⬜ |
| 8 | Corporate announcements, earnings calendar, news integration | ⬜ |
| 9 | Testcontainers integration suite, security audit, performance tuning, CI/CD polish, deployment docs | ⬜ |

Each phase lands with: architecture notes, migrations, backend APIs, React pages wired via TanStack Query, validation + exception handling, tests, API examples, README updates.
