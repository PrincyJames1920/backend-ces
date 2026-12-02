# CES Entitlements API (`ces-entitlements-api`)

Java 17 LTS + Spring Boot 3.5.16 backend service for the Central Entitlement Service (CES) Entitlements POC.

## Prerequisites

- **Java 17 LTS** (`17.0.10+`)
- Maven Wrapper (`./mvnw` / `mvnw.cmd`) is included in this repository.

## Running Locally

```bash
./mvnw clean spring-boot:run
```

- Service URL: `http://localhost:8080`
- Health Check: `http://localhost:8080/actuator/health`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI Spec: `http://localhost:8080/v3/api-docs`

## Seed Data & Test Credentials

All data is held in thread-safe in-memory repositories loaded at startup from `src/main/resources/seed/`:

- `users.json`
- `clients.json`
- `deployments.json`
- `entitlements.json`
- `usage.json`
- `audit-seed.json` is a template, not a list of events: `AuditSeedSynthesizer` expands its daily volume offsets (days-ago `-29..0`) and fixed "today" rows at startup, relative to the server clock. A fixed PRNG seed gives identical volumes and ordering on every launch; timestamps shift with the server's calendar date. History is in-memory and regenerated at each startup.

### Audit & Reports

- `GET /api/v1/reports` returns `metrics`, `dailyChecks`, and a paged `auditLog` (newest first) scoped to the caller's held clients plus the caller's own sign-in and sign-out events.
- Query parameters: `dateRange` (`today`, `7d` default, `30d`), `from` / `to` (inclusive ISO dates; explicit dates take precedence over `dateRange`, and an invalid `dateRange` is still rejected). `from` alone runs through today; `to` alone covers the seven days ending on `to`. Windows may not exceed 366 days. Also `client`, `account` (alias `accountNumber`), `eventType` (`CHECK`, `CREATE`, `EDIT`, `SIGN_IN`, `SIGN_OUT`), `page` (default 0), and `size` (default 20, max 100).
- Response: `metrics` (`totalChecks`, `allowed`, `denied`, `allowedRate`, `deniedRate`, `limitChanges`, `activeEntitlements`), `dailyChecks` (`date`, `allowedCount`, `deniedCount`, zero-filled per day), `auditLog` (`id`, `timestamp`, `user`, `action`, `result`, `clientId`, `accountNumber`, `eventType`), and `auditLogTotalElements`.
- Errors: invalid parameters return HTTP 400 (ProblemDetail); a missing or invalid bearer token returns HTTP 401.

### Test Accounts (POC Only)

- **Corporate SSO (Default):** Click **Sign in with corporate SSO** or call `POST /api/v1/auth/sso` to sign in as `Bank User` (`user@bank.com`, held clients: `Qualia`, `SoftPro`).
- **Administrator Fallback:**
  - Username: `admin@bank.com`
  - Password: `Password123!`
  - Controlled by `ces.auth.admin-fallback.enabled` in `src/main/resources/application.yml` (default `true`).

## Verification Gates

Run the full verification suite (Spotless formatting, Checkstyle, ArchUnit, JUnit 5 unit & integration tests, JaCoCo >= 80% line coverage):

```bash
./mvnw clean verify
```

To auto-format Java sources with Google Java Format:

```bash
./mvnw spotless:apply
```
