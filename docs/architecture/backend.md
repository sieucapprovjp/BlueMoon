# Backend

## Status

The backend foundation is initialized. It provides a health endpoint, shared HTTP errors, request IDs, local CORS, and PostgreSQL/Flyway configuration. The `account` entities, ADR-006 initial-administrator bootstrap, activation-token lifecycle, post-commit email-adapter event, Lane A4 authentication core, and A6 feature-role authorization are implemented. A4 covers staff account lifecycle, activation, login, JWT access tokens, rotating refresh sessions, profile/password changes, and password reset. A6 requires bearer authentication for feature lanes and limits them to `ACCOUNT_ADMIN` or `STAFF`.

## Stack

- Java 17
- Spring Boot 3.5.16 with Maven Wrapper
- Spring Web
- Spring Data JPA
- Spring Validation
- Spring Security with JWT bearer authentication; JJWT 0.13.0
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

The base Java package is `vn.bluemoon`. The shared packages, `system/controller/HealthController`, the `apartment`, `person`, `temporaryrecord`, `account`, and `activation` slices, and the shared `event` package exist; `<feature>` illustrates the structure for future approved work:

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
- Maven Wrapper 3.3.4 downloads Maven 3.9.11 with a SHA-256 check. The build targets Java 17.
- Root launch scripts load the permitted backend settings from `.env` as literal strings. Existing process variables take precedence.
- Hibernate validates the schema; only Flyway changes it. Migrations `V1` through `V4` establish the approved account, population, and fee-collection schema. E1/E2 actor columns remain nullable until those feature slices persist and verify authenticated actor ids; this audit follow-up is separate from A6 route protection. Future changes require new immutable migrations.

## Security

- Current guard: stateless Spring Security, with form login, HTTP Basic, sessions, and framework logout disabled. `GET /health`, local-profile API docs, and the documented login/activation/refresh/reset endpoints are public. Account administration requires `ACCOUNT_ADMIN`; self-service routes require authentication; feature routes require `ACCOUNT_ADMIN` or `STAFF`. All other requests are denied. No generated development user or password is created.
- `local` enables public Swagger UI and generated OpenAPI documentation. Both are disabled by default outside that profile. Do not use the `local` profile in production.
- CSRF is disabled for the planned bearer-token API; CORS accepts the exact `FRONTEND_ORIGIN` and does not allow credentialed cookies. Revisit this configuration if the later auth decision uses cookies.
- Authentication uses JWT bearer access tokens validated by the security filter; persisted refresh-session state is checked for each access token.
- Token policy: 30-minute access tokens and 30-day sliding refresh sessions with rotation and family revocation on reuse (ADR-009/012).
- Password-reset requests use per-email in-process throttling; replace with shared infrastructure before multi-instance deployment.
- Deployments must supply `APP_JWT_SECRET`; the local placeholder is for development only.
- Input validation: required at system boundaries
- Secret management: to be defined before deployment

## Verification

Use JUnit 5 and Mockito for unit tests and Spring Boot Test for framework integration tests. Maven tests must run in CI after initialization.

`mvnw test` runs MVC/security/error tests without a database. `mvnw verify` also runs `FoundationIT` and `DatabaseSchemaIT` against a configured PostgreSQL 18 database and packages the application; it intentionally fails when the database is unavailable. The schema test verifies all 22 tables, extensions, UUIDv7, receipt sequences, temporal integrity, and sequential migration from `V1` through `V3`. GitHub Actions supplies an isolated PostgreSQL 18 service for this check.

`/health` is a liveness response, not a continuous database-readiness probe. Startup and integration tests verify database access, Flyway wiring, and the approved schema. Future migrations must extend the schema verification tests.

### Verification Record (2026-09-26)

Maven Wrapper `verify`, invoked through the Windows launcher on JDK 17, passed 12 MVC/security/error tests and 1 integration test using a temporary native PostgreSQL 18.6 instance. Packaging produced the executable JAR. Compose configuration was validated, but container startup could not be exercised because the host Docker engine was unavailable. The GitHub Actions workflow is configured but has not been run remotely in this task.

The Boot-managed Flyway 11.7.2 release emits a PostgreSQL 18 compatibility warning (its tested maximum is PostgreSQL 17). Connection, history-table creation, validation, and application startup passed during foundation verification. The domain migrations now have PostgreSQL 18 integration coverage; keep that check green and retain the approved dependency policy rather than silently overriding the managed version.

### Database Verification Record (2026-10-14)

Docker Compose started a healthy PostgreSQL 18.6 container on `127.0.0.1:5433`, with the native PostgreSQL service on port 5432 left running. Flyway applied the unchanged `V1`–`V3` migrations on the empty public schema. Maven `verify` passed 12 web tests and 6 integration tests, including the 22-table inventory, required extensions, UUIDv7, receipt sequences, overlapping ownership rejection, head-term membership coverage, and sequential `V1` → `V2` → `V3` migration in an isolated schema. Test fixtures were rolled back and the isolated schema was removed; the public domain tables remain empty. The executable JAR was built.

The local JVM is JDK 21.0.7 with Java 17 compilation target; this run does not replace CI validation on JDK 17. `JAVA_TOOL_OPTIONS=-Duser.timezone=UTC` was required because the host's `Asia/Saigon` timezone name was rejected during JDBC connection startup. `DatabaseSchemaIT` now starts a servlet web environment so the application's security configuration is available.
