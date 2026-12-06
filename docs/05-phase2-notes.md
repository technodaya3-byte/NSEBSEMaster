# Phase 2 — NSE/BSE Instrument Master

## Architecture & Design Decisions

- **ISIN-first dedup**: one `companies` row per ISIN, no matter how many exchanges list it.
  `instrument_listings` carries the exchange-specific symbol/code with two guards:
  `UNIQUE (instrument_id, exchange_id)` (a security lists once per exchange) and
  `UNIQUE (exchange_id, exchange_symbol)` (a symbol belongs to one company per exchange).
- **Import resolution order** (`InstrumentImportService`):
  1. Symbol-owner conflict check: if the (exchange, symbol) is already owned by a different
     ISIN, the row is rejected and counted in `symbolConflicts` — nothing is written.
  2. Company by ISIN (create if missing).
  3. Equity instrument per company (create if missing).
  4. Listing create, or reactivate/status/symbol sync if it exists (idempotent re-imports).
- Every import writes an `ingestion_logs` row (provider = `<EXCHANGE>_MASTER_FILE`,
  operation, rows processed, created/updated/conflict counters, outcome `OK`/`PARTIAL`,
  duration, message).
- No live data is fetched in this phase. Master files come from official exchange feeds
  uploaded by an admin; the provider SPI with freshness tagging arrives in Phase 3.
- Read side: `GET /api/v1/instruments` uses JPA Specifications (status, free-text query,
  instrument type, sector, exchange) with batch-fetched listings to avoid N+1, and a
  page-size clamp (default 20, max 100).

## Migrations

- `V3__instruments.sql` — `companies`, `instruments`, `instrument_listings`, `ingestion_logs`
  with unique constraints, FKs, and indexes.

## API Endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/v1/instruments` | optional | Paged search: `q`, `type`, `sector`, `exchange`, `page`, `size` |
| GET | `/api/v1/instruments/by-symbol?exchange=NSE&symbol=INFY` | optional | Lookup by exchange symbol (listings fetched) |
| GET | `/api/v1/instruments/{id}` | optional | Instrument detail with listings |
| POST | `/api/v1/admin/instruments/import` | ADMIN | Multipart CSV import (`file`, `exchange`) |
| GET | `/api/v1/admin/ingestion/logs` | ADMIN | Paged ingestion history |

## Sample Requests & Responses

### Search

```
GET /api/v1/instruments?q=INFY&exchange=NSE&page=0&size=20
```

```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "…uuid…",
        "symbol": "INFY",
        "name": "Infosys Limited",
        "isin": "INE009A01021",
        "instrumentType": "EQUITY",
        "sector": "IT",
        "listings": [{ "exchange": "NSE", "exchangeCode": "NSE", "status": "ACTIVE" }]
      }
    ],
    "page": 0, "size": 20, "totalElements": 1, "totalPages": 1
  },
  "message": null,
  "timestamp": "…"
}
```

### Admin import (BSE master file)

```
POST /api/v1/admin/instruments/import
Content-Type: multipart/form-data
Authorization: Bearer <admin-access-token>

file=@EQ_ISINCODE.csv ; exchange=BSE
```

```json
{
  "success": true,
  "data": {
    "exchange": "BSE",
    "rowsProcessed": 5142,
    "companiesCreated": 5142,
    "instrumentsCreated": 5142,
    "listingsCreated": 5142,
    "listingsUpdated": 0,
    "symbolConflicts": 0,
    "skipped": 3,
    "durationMs": 18432,
    "outcome": "OK"
  },
  "message": null,
  "timestamp": "…"
}
```

Re-importing the same file is idempotent: counters shift to `listingsUpdated`,
`companiesCreated: 0`. A row whose (exchange, symbol) is already mapped to another ISIN is
rejected with `symbolConflicts` incremented and recorded in the log message.

### Symbol-owner conflict example

```
POST /api/v1/admin/instruments/import  (file contains: RELIANCE,Some Other Ltd,INE999A01010)
→ HTTP 200 with data.symbolConflicts=1, outcome=PARTIAL; existing RELIANCE listing untouched
```

## Cross-Exchange Dedup (tested)

`Infosys` (ISIN `INE009A01021`) imported first via NSE, then via BSE with symbol `500209`:
one `companies` row, one `instruments` row, two `instrument_listings` rows. Covered in
`InstrumentImportServiceTest` along with idempotent re-import, symbol-conflict rejection,
unknown-exchange failure, and ingestion-log assertions.

## Frontend

- `/stocks` page (`StocksPage.tsx`): debounced search (350 ms), exchange + instrument-type
  filters, paginated table, skeleton loaders, empty/error states.
