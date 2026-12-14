# Backend

## Status

The backend is complete for v1.0 and v2.0: every operation in `contracts/openapi.yaml` is implemented. Beyond the health endpoint, shared HTTP errors, request IDs, a default-deny security guard, local CORS and PostgreSQL/Flyway configuration, it provides the ADR-006 initial-administrator bootstrap, staff and resident accounts, JWT authentication, SMTP delivery, the apartment, person, household and temporary-record slices, and the fee, parking and utility slices.

## Stack

- Java 17
- Spring Boot 3.5.16 with Maven Wrapper
- Spring Web
- Spring Data JPA
- Spring Validation
- Spring Security with JJWT 0.13.0 for JWT bearer tokens
- Flyway
- PostgreSQL 18
- springdoc-openapi 2.9.1 with Swagger UI
- JUnit 5, Mockito, and Spring Boot Test

## Responsibilities

- Enforce business rules and authorization.
- Validate all external input.
- Provide APIs matching `contracts/openapi.yaml`.
- Own database access and transactional consistency.
- Emit useful operational logs without exposing secrets.

## Structure And Layers

The base Java package is `vn.bluemoon`. Feature packages include `account`, `activation`, `auth`, `apartment`, `person`, `household`, `temporaryrecord`, `residentaccount`, `export`, `mail`, `fee` and `system`, next to the shared `common`, `config` and `event` packages. Each `<feature>` follows this structure:

```text
backend/
  src/main/java/vn/bluemoon/
    BluemoonApplication.java
    config/
    common/exception/
    system/controller/
    <feature>/
      controller/
      dto/
      service/
      repository/
      entity/
  src/main/resources/
    application.yaml
    application-local.yaml
    db/migration/
  src/test/java/vn/bluemoon/
```

Tests mirror the package under test. Create feature folders only when approved work needs them. Shared code must be technical and reusable; feature rules stay inside the owning feature.

The lane E fee slices live in `fee/rate`, `fee/campaign`, and `fee/billing`. `fee/billing/reference` is a documented read-only bridge over the approved V2 apartment tables; it imports no apartment entity or repository and is replaced when lane B publishes a reference service.

The v2.0 slices live in `fee/parking` (vehicles, per-vehicle rates, parking billing) and `fee/utility` (provider notices and charges). They reuse `fee/common` (`FeeListRules`, `ChargeSettlement`), the `FeeException` error model, and the lock-then-verify transaction pattern; `fee/collection` allocates receipts across the three charge families in a fixed lock order (mandatory, parking, utility) and `fee/statistics` adds `FamilyStatisticsService`; `residentaccount` serves `GET /resident/charges`. Parking and utility amounts are never hardcoded: rates are rows, utility amounts come from the notice. Parking confirmation is recorded on `billing_cycle` (`V9`) so an empty month is still idempotent.

Use only the layers justified by the application. The initial request flow is:

```text
Controller -> Service -> Repository -> PostgreSQL
```

Controllers own HTTP mapping and request validation. Services own business rules and transaction boundaries. Repositories own persistence access. API DTOs must not expose JPA entities directly.

All code must compile for Java 17 and must not use newer Java language features. Spring Boot must not be upgraded to 4.x without an accepted architecture decision.

## Configuration

- Read runtime configuration from environment variables.
- Fail clearly when required values are missing.
- Never commit production credentials.
- The initial-administrator bootstrap reads `APP_INITIAL_ADMIN_ENABLED`, `APP_INITIAL_ADMIN_EMAIL`, and `APP_INITIAL_ADMIN_FULL_NAME` (ADR-006). It is disabled by default and runs only against an empty account store. Operator recovery is the explicit `--recover-initial-admin` startup option, never a stored setting; it rotates the pending token only while no activated administrator exists and skips with a warning otherwise.
- Maven Wrapper 3.3.4 downloads Maven 3.9.11 with a SHA-256 check (it needs `unzip`; see the setup troubleshooting). The build targets Java 17. `backend/Dockerfile` builds the executable JAR with the wrapper and runs it as a non-root user.
- Root launch scripts load the permitted backend settings from `.env` as literal strings. Existing process variables take precedence.
- Hibernate validates the schema; only Flyway changes it. Migrations `V1` through `V6` establish the account, population, and fee-collection schema; `V4` and `V5` keep the fee actor columns nullable only for rows created before A6, and `V6` adds the password-reset token table. `V7` adds resident accounts (ADR-019), `V8` the vehicle, parking and utility tables, and `V9` the parking confirmation marker. Future changes require new immutable migrations; the next number is `V10`.

## Security

- Current guard: stateless Spring Security, with form login, HTTP Basic, sessions, and logout disabled. Only `GET /health` is public by default; all other requests are denied. No generated development user or password is created.
- `local` enables public Swagger UI and generated OpenAPI documentation. Both are disabled by default outside that profile. Do not use the `local` profile in production.
- CSRF is disabled because the API uses bearer tokens; CORS accepts the exact `FRONTEND_ORIGIN` and does not allow credentialed cookies. Revisit this configuration if authentication ever moves to cookies.
- Authentication: JWT bearer tokens (JJWT, HS256) with the ADR-012 policy. `JwtAuthenticationFilter` maps the token role to `ROLE_<role>`; feature lanes require `ACCOUNT_ADMIN` or `STAFF`. Staff and resident account operations (activation, login, refresh, logout, profile, password change and reset) are all implemented.
- Token issuance, expiration, refresh, and revocation: 30-minute access tokens, rotating hashed refresh sessions with 30-day sliding expiry and family revocation on reuse. The signing key is `APP_AUTH_JWT_SECRET`.
- Rate limiting: not implemented
- Input validation: required at system boundaries
- Secret management: environment variables only; production secrets are configured in Render and never committed

## Verification

Use JUnit 5 and Mockito for unit tests and Spring Boot Test for framework integration tests. Maven tests run in CI.

`mvnw test` runs MVC/security/error tests without a database. `mvnw verify` also runs every `*IT` class (for example `FoundationIT`, `DatabaseSchemaIT`, and the v2.0 `VehicleIT`, `ParkingBillingIT`, `UtilityChargeIT`) against a configured PostgreSQL 18 database and packages the application; it intentionally fails when the database is unavailable. The schema test verifies all 32 tables, extensions, UUIDv7, receipt sequences, temporal integrity, and sequential migration through `V9`, including that pre-`V8` allocations remain `MANDATORY`. Integration tests clean up the rows they create but assume an isolated scratch database; point `SPRING_DATASOURCE_URL` at one and keep `APP_FEE_DEFAULT_RATES_ENABLED=false`, because the seeded 2027 operating rates collide with `CrossLaneFlowIT`. GitHub Actions supplies an isolated PostgreSQL 18 service for this check.

`/health` is a liveness response, not a continuous database-readiness probe. Startup and integration tests verify database access, Flyway wiring, and the approved schema. Future migrations must extend the schema verification tests.

### Historical Verification Records

The two records below document the foundation milestones and are kept for traceability; the current verification is in `docs/project/tasks.md`.

#### Foundation (2026-09-26)

Maven Wrapper `verify`, invoked through the Windows launcher on JDK 17, passed 12 MVC/security/error tests and 1 integration test using a temporary native PostgreSQL 18.6 instance. Packaging produced the executable JAR. Compose configuration was validated, but container startup could not be exercised because the host Docker engine was unavailable. The GitHub Actions workflow now runs these checks on every push and pull request.

The Boot-managed Flyway 11.7.2 release emits a PostgreSQL 18 compatibility warning (its tested maximum is PostgreSQL 17). Connection, history-table creation, validation, and application startup passed during foundation verification. The domain migrations now have PostgreSQL 18 integration coverage; keep that check green and retain the approved dependency policy rather than silently overriding the managed version.

#### Database (2026-10-14)

Docker Compose started a healthy PostgreSQL 18.6 container on `127.0.0.1:5433`, with the native PostgreSQL service on port 5432 left running. Flyway applied the unchanged `V1`–`V3` migrations on the empty public schema. Maven `verify` passed 12 web tests and 6 integration tests, including the 22-table inventory, required extensions, UUIDv7, receipt sequences, overlapping ownership rejection, head-term membership coverage, and sequential `V1` → `V2` → `V3` migration in an isolated schema. Test fixtures were rolled back and the isolated schema was removed; the public domain tables remain empty. The executable JAR was built.

The local JVM is JDK 21.0.7 with Java 17 compilation target; this run does not replace CI validation on JDK 17. `JAVA_TOOL_OPTIONS=-Duser.timezone=UTC` was required because the host's `Asia/Saigon` timezone name was rejected during JDBC connection startup. `DatabaseSchemaIT` now starts a servlet web environment so the application's security configuration is available.
