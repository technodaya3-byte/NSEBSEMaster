# Phase 1 — Project Foundation & Authentication

## Scope

1. Repository layout, Docker Compose (PostgreSQL, Redis, backend, frontend)
2. Spring Boot 3.5 / Java 21 skeleton with Flyway migrations and the core identity schema
3. JWT authentication: register, login, refresh-token rotation with reuse detection, email verification, forgot/reset password
4. Role-based access control (`USER`, `ADMIN`), BCrypt password hashing
5. React + Vite + TypeScript + Tailwind shell with router, protected routes, auth store, Axios client with automatic token refresh
6. Swagger/OpenAPI, Actuator health, global exception handling, unit tests

## API Endpoints (Phase 1)

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | /api/v1/auth/register | public | Create account (USER role), send verification email (dev: logged) |
| POST | /api/v1/auth/login | public | Obtain access + refresh tokens |
| POST | /api/v1/auth/refresh | public (refresh token in body) | Rotate refresh token, new access token |
| POST | /api/v1/auth/logout | authenticated | Revoke presented refresh token |
| POST | /api/v1/auth/verify-email | public | Consume email verification token |
| POST | /api/v1/auth/forgot-password | public | Issue password reset token |
| POST | /api/v1/auth/reset-password | public | Reset password with token |
| GET  | /api/v1/users/me | authenticated | Current user profile |
| GET  | /api/v1/admin/ping | ADMIN | Role-based access demo |

Sample responses use the common envelope:

```json
// POST /api/v1/auth/login → 200
{
  "success": true,
  "data": {
    "accessToken": "eyJhbGciOi...",
    "refreshToken": "8f1c...",
    "user": { "id": "0b8f...", "email": "user@example.com", "fullName": "Asha Rao",
              "roles": ["USER"], "emailVerified": false }
  },
  "message": null,
  "timestamp": "2025-01-01T10:00:00Z"
}
```

```json
// POST /api/v1/auth/login (bad password) → 401
{
  "success": false,
  "data": null,
  "message": "Invalid email or password",
  "timestamp": "2025-01-01T10:00:05Z"
}
```

## Error Handling

`ApiException` family → `GlobalExceptionHandler` (`@RestControllerAdvice`) maps to HTTP codes: 400 validation (field errors map), 401 invalid credentials, 404 unknown resource, 409 duplicate email/token reuse, 500 unexpected. Validation errors return `{"success":false,"message":"Validation failed","data":{"errors":{"email":"must be a valid email address"}}}`.

## Database Migrations

- `V1__init_identity.sql` — `users`, `roles`, `user_roles`, `refresh_tokens` with FKs, unique constraints, indexes, audit columns.
- `V2__seed_reference.sql` — roles (`USER`, `ADMIN`), exchanges (`NSE`, `BSE`), the `MOCK` data provider row.

Later phases extend the schema via additional `Vn__` migrations only — no manual DDL outside Flyway.

## Running Locally

```bash
cp .env.example .env          # set JWT_SECRET etc.
docker compose up --build     # frontend :5173, backend :8080, postgres :5432, redis :6379
```

Swagger: http://localhost:8080/swagger-ui.html
