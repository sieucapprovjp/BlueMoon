# Testing Strategy

## Goals

Tests should protect important product behavior, contracts, data integrity, and security boundaries without duplicating implementation details.

## Test Levels

| Level | Scope | Expected use |
| --- | --- | --- |
| Unit | Isolated business logic | Fast feedback for rules and edge cases |
| Integration | Database, framework, or service boundaries | Verify real component interaction |
| Contract | OpenAPI and client/server compatibility | Prevent interface drift |
| End-to-end | Critical user journeys | Playwright specs in `frontend/e2e/` against the running Compose `app` stack; the cross-lane business flows are also covered by the backend `CrossLaneFlowIT` and `ParkingUtilityFlowIT` |

## Backend

- D2 temporary-record tests and cross-lane integration limits are documented in [the D2 handoff](../project/plans/temporary-records-d2.md#verification-and-remaining-work). `TemporaryRecordIT` runs with the existing Maven Failsafe/PostgreSQL 18 CI job; no new test service is needed.
- JUnit 5 is the test framework.
- Mockito provides test doubles for isolated unit tests.
- Spring Boot Test covers framework wiring, security, persistence, and HTTP integration.
- PostgreSQL integration tests must exercise database-specific behavior when an in-memory substitute would differ.

## Frontend

- Vitest is the test runner.
- React Testing Library verifies components through user-observable behavior.
- Network behavior should be tested at the API boundary rather than by mocking TanStack Query internals.
- Critical routing, loading, empty, success, and error states require coverage.
- Browser end-to-end specs (`frontend/e2e/*.spec.ts`, Playwright) cover the staff journey: activation from the emailed link, sign-in failure and success, route protection, creating an apartment, and the parking preview of an apartment without an owner (a warning, not a `409`). They are excluded from Vitest and seed extra data through the API only when the UI path would add no value.

## Required Coverage

- Acceptance criteria for each implemented user story
- Authorization and validation failures
- Important database constraints and transactions
- API responses documented in OpenAPI
- Critical frontend loading, empty, error, and success states

## Test Data

- Use deterministic fixtures or factories.
- Do not use production data or real credentials.
- Isolate tests so order does not affect results.

## Continuous Integration

GitHub Actions validates repository structure, the OpenAPI file and the contract tests, runs backend `verify` on Java 17 with a PostgreSQL 18 service, and runs the frontend checks below on Node 24:

- Backend Maven test and package
- Frontend ESLint and Prettier checks
- Frontend TypeScript checking
- Frontend Vitest tests
- Frontend Vite production build
- Browser end-to-end tests in a separate job that builds the Compose `app` stack and runs Playwright with Chromium

## Commands

| Area | Command |
| --- | --- |
| Repository validation | Defined in `.github/workflows/ci.yml` |
| OpenAPI and D1 payload checks | Install `contracts/requirements-test.txt` in a Python virtual environment, then run `python -m unittest discover -s contracts/tests -v` from the root; see [D1 validation](../project/plans/temporary-records-d1.md#review-and-validation) |
| Backend tests (no DB) | `bash scripts/backend.sh test` or `powershell -File scripts/backend.ps1 test` from the repository root |
| Backend build and integration tests | `bash scripts/backend.sh verify` or `powershell -File scripts/backend.ps1 verify`, with PostgreSQL running; or `bash mvnw verify` from `backend/` with the environment variables set |
| Frontend tests | `npm run test` from `frontend/` |
| Frontend lint and format | `npm run lint` and `npm run format:check` from `frontend/` |
| Frontend typecheck | `npm run typecheck` from `frontend/` |
| Frontend build | `npm run build` from `frontend/` |
| Browser end-to-end tests | `npm run test:e2e` from `frontend/`, with the `app` stack running; see [`setup.md`](setup.md#browser-end-to-end-tests) |
