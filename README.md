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
- `audit-seed.json`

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
