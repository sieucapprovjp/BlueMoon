# API

This document records API-level rules and design notes. The machine-readable source of truth is [`contracts/openapi.yaml`](../../contracts/openapi.yaml).

The API uses REST and OpenAPI 3.1. The backend exposes generated API documentation and Swagger UI through springdoc-openapi 2.9.1.

## Base Path

All application endpoints should use the `/api/v1` prefix. Health checks may remain outside the versioned API.

## Format

- Requests and responses use JSON unless an endpoint explicitly documents another media type.
- Property names use `camelCase`.
- Calendar dates use ISO 8601 `YYYY-MM-DD` without a timezone; timestamps represent instants in UTC with a `Z` suffix.
- Resource identifiers are strings at the API boundary.

## Collection Conventions

These conventions apply when an approved endpoint needs pagination; they do not add search/filter features to the PRD.

- `page` is zero-based, defaults to `0`, and must be nonnegative.
- `size` defaults to `20` and must be between `1` and `100`.
- An optional `sort` uses `field,asc` or `field,desc`. Initially accept one sort field per request; each endpoint defines its allowed fields and default order.
- Reject unsupported sorting fields or directions and out-of-range parameters with `422`. Malformed parameter types return `400`.
- Define stable ordering with an agreed unique tie-breaker for each paginated resource. Never pass unchecked client field names into a database query.
- Paginated results return `{ items, page, size, totalElements, totalPages }`. `page` and `size` echo the effective request values. `totalPages` is zero when `totalElements` is zero; a page beyond the last page returns an empty `items` array with the actual totals.
- Each operation must define the concrete `items` schema and reference the reusable parameters and `PageMetadata` in OpenAPI. Non-paginated results retain their operation-specific shape.
- Search/filter fields, defaults, and permissions remain per-feature decisions backed by the PRD.

## Validation

The backend is authoritative. Frontend validation improves feedback and should match the contract. Invalid JSON, parameter type conversion, or date syntax returns `400`; validly parsed input violating constraints returns `422`; uniqueness or current-state conflicts return `409`.

Validation errors use `VALIDATION_FAILED` with typed details as documented in [`error_handling.md`](error_handling.md). Do not expose persistence entities or database exception text.

## Authentication

A6 update (2026-12-12): every feature operation in `contracts/openapi.yaml` now declares `bearerAuth` and requires an `ACCOUNT_ADMIN` or `STAFF` access token (FR-AUTH-014); the earlier `security: []` and `x-target-security` markers are gone. The temporary-record, household, apartment, person, fee, campaign and billing routes use `hasAnyRole(ACCOUNT_ADMIN, STAFF)`; anonymous callers receive `401` and other roles `403`. Public operations are `GET /health`, `POST /api/v1/auth`, `POST /api/v1/auth/refresh`, `POST /api/v1/auth/request-reset`, `POST /api/v1/auth/reset` and `POST /api/v1/accounts/{accountId}/activate`; `POST /api/v1/auth/logout`, `GET`/`PUT /api/v1/me` and `PUT /api/v1/auth/change-password` accept any valid token; listing, issuing, replacement links, disable and restore under `/api/v1/accounts` require `ACCOUNT_ADMIN`. Everything else stays denied. See the [household and A6 handoff](../project/plans/household-c3-a6.md). A token whose account is no longer `ACTIVE` (for example disabled) is treated as anonymous on the next request, even before it expires (2026-12-13).

JWT bearer authentication is implemented with JJWT (HS256, signing key from `APP_AUTH_JWT_SECRET`; a blank or short value falls back to an ephemeral per-process key with a warning, so set it in any shared environment). Staff access tokens last 30 minutes and carry `sub` (account id), `role`, `sid` (refresh-session family) and `jti`. Refresh tokens are opaque, stored hashed, rotated on every use, slide for 30 days, and reuse of a rotated token revokes the whole family (ADR-012).

Resident identity is a separate authentication domain: a household has one account for its current head, provisioned by staff invitation at `POST /api/v1/households/{householdId}/resident-account/invitation`. Public resident operations are `POST /api/v1/resident/accounts/{id}/activate`, `POST /api/v1/resident/auth`, and `POST /api/v1/resident/auth/refresh`; resident logout and `GET /api/v1/resident/portal` require a resident token. Resident refresh sessions and tokens are stored separately from staff sessions. Every resident request checks that the account still matches the current head term and has an active session, so transferring headship or closing a household immediately revokes the former representative's access. Staff tokens cannot access resident routes, and resident tokens cannot access staff routes. The resident portal derives its household from the authenticated account and does not accept a client-supplied household identifier (ADR-019).

The `local` profile additionally exposes Swagger UI and generated API docs. They are disabled by default in other environments. `/health` reports process liveness; database connectivity is verified at startup and in integration tests rather than on every health request.

OpenAPI operations must declare their security requirements explicitly. Public endpoints must not inherit protection accidentally.

## v2.0 Route Families

Authoritative definitions are in [`contracts/openapi.yaml`](../../contracts/openapi.yaml); rules from ADR-016 through ADR-018:

| Family | Routes | Notes |
| --- | --- | --- |
| Vehicles | `/api/v1/vehicles`, `/{id}`, `/{id}/deregister` | Plates are normalized server-side; a vehicle returns its `registrations` history; nothing is deleted. |
| Parking rates | `/api/v1/vehicle-fee-rates`, `/{id}/close` | Effective-dated per fee code; no seeded value. |
| Parking charges | `/api/v1/parking-charges` (+ `/preview`, `/confirm`, `/{id}/void`, `/{id}/replace`) | `POST /preview` is never persisted; `POST /confirm` is `201` when created and `200` when the month was already confirmed; replace is atomic and idempotent. |
| Utility | `/api/v1/utility-notices` (+ `/{id}/void`, `/{id}/replace`), `/api/v1/utility-charges` | A notice creates its charge immediately; `POST` is `201` or an idempotent `200`; correction uses `/replace` with a reason. |
| Receipts | `POST /api/v1/payment-receipts` | Each allocation sets exactly one of `mandatoryChargeId`, `parkingChargeId`, `utilityChargeId`; responses report `chargeFamily`, `serviceMonth` and family context. |
| Statistics | `/api/v1/statistics/parking-fees`, `/utility-charges` | Computed from non-reversed receipts, grouped by `serviceMonth`. |
| Resident | `GET /api/v1/resident/charges` | Read-only parking and utility charges of the household; `GET /api/v1/resident/portal` keeps its v1.0 shape. |

Every v2.0 staff route requires `ACCOUNT_ADMIN` or `STAFF`; `/resident/charges` requires a resident token. All v1.0 request and response fields keep their meaning (allocations default to `MANDATORY`).

## Responses

Successful responses return the resource or result directly unless a shared envelope is approved in [`decisions.md`](decisions.md).

Errors follow the structure defined in [`error_handling.md`](error_handling.md).

## Change Process

1. Update `contracts/openapi.yaml`.
2. Review compatibility and security implications.
3. Implement backend behavior.
4. Update frontend integration.
5. Add contract and integration tests.

Breaking changes require a new API version or an accepted architecture decision.
