# Lane E1 — Fee Rates And Contribution Campaigns

Drafted and implemented 2026-12-12 by htran. Suggested reviewer: Khánh Phùng (lane C).
Requirements: US-FEE-001/003, FR-FEE-001/003/007, ADR-008. The contract merged as PR #12;
the implementation landed on the same branch. Both tables already exist in
`V3__create_fee_collection_schema.sql`; Flyway `V4` only relaxes their actor columns until A6.

## Scope

This is the contract-first deliverable for E1, the two independent slices:

- `fee_rate`: effective-dated service and management rates with no overlap, no seeding,
  and no hard delete.
- `contribution_campaign`: lifecycle-managed voluntary campaigns that never create debt.

Billing cycles, mandatory charges, receipts, reversals, and statistics belong to E2–E4 and
are not part of this contract.

## Implementation

- Backend packages: `vn.bluemoon.fee.rate` and `vn.bluemoon.fee.campaign`, with shared
  strict-request/date handling and one scoped exception handler in `vn.bluemoon.fee.common`.
  Both slices use `JdbcTemplate` so the month range, exclusion constraint, and generated
  month keys stay authoritative in PostgreSQL.
- `fee_rate`: list/create/get/close, allowlisted sorting, a 1–100 page size, first-of-month
  validation, rate-range validation per fee code, `409 FEE_RATE_OVERLAP`, and
  `409 FEE_RATE_ALREADY_CLOSED`.
- `contribution_campaign`: list/create/get/update/activate/close/cancel with a row lock for
  every transition, draft-only replacement, and `409 CAMPAIGN_HAS_CONTRIBUTIONS` backed by
  the non-reversed receipt query.
- Flyway `V4__relax_fee_configuration_actor_constraints.sql` makes `created_by`/`updated_by`
  nullable on `fee_rate` and `contribution_campaign`, matching V2. A6 records the actor;
  no fake account is seeded.
- `SecurityConfig` temporarily permits `/api/v1/fee-rates/**` and
  `/api/v1/contribution-campaigns/**` for the lane E development rule until A6.
- Frontend: `src/features/fee-rate` (list/filter, create, close dialog) and
  `src/features/contribution-campaign` (list/filter, create/edit draft, activate/close/cancel
  dialogs), with routes and shell navigation. Both consume the flat pagination shape.

## Fee Rates

| Operation | Method and path | Behavior |
| --- | --- | --- |
| `listFeeRates` | `GET /api/v1/fee-rates` | Filters by `feeCode` and `effectiveMonth`; page/size/sort. |
| `createFeeRate` | `POST /api/v1/fee-rates` | Creates one month-bounded period; overlap with the same code returns `409`. |
| `getFeeRate` | `GET /api/v1/fee-rates/{id}` | Returns one period, including an open-ended one. |
| `closeFeeRate` | `POST /api/v1/fee-rates/{id}/close` | Sets the exclusive `effectiveTo` of an open-ended period. |

- `effectiveFrom` and `effectiveTo` are the first day of a month; the period is
  `[effectiveFrom, effectiveTo)` and `effectiveTo` may be omitted.
- `SERVICE_FEE` is within 2,500–16,500 VND/m²/month; `MANAGEMENT_FEE` is at least 7,000.
- Rates are immutable in value. A change closes the current period and creates a new one,
  so existing charges keep their rate snapshot.
- Closing a rate does not rewrite charges already created from it. The rate and its history
  are never deleted.
- Default order is `effectiveFrom` ascending with an `id` tie-breaker; sort fields are
  `feeCode`, `effectiveFrom`, `rateVndPerSquareMeter`, and `createdAt`.

## Contribution Campaigns

| Operation | Method and path | Behavior |
| --- | --- | --- |
| `listContributionCampaigns` | `GET /api/v1/contribution-campaigns` | Filters by name, status, and overlap with a date range. |
| `createContributionCampaign` | `POST /api/v1/contribution-campaigns` | Creates a `DRAFT` with an inclusive date range and optional amounts. |
| `getContributionCampaign` | `GET /api/v1/contribution-campaigns/{id}` | Returns one campaign. |
| `updateContributionCampaign` | `PUT /api/v1/contribution-campaigns/{id}` | Full replacement, allowed only while `DRAFT`. |
| `activateContributionCampaign` | `POST .../{id}/activate` | `DRAFT` → `ACTIVE`. |
| `closeContributionCampaign` | `POST .../{id}/close` | `ACTIVE` → `CLOSED`. |
| `cancelContributionCampaign` | `POST .../{id}/cancel` | `DRAFT`/`ACTIVE` → `CANCELLED` when no non-reversed receipt exists. |

- Lifecycle is `DRAFT`, `ACTIVE`, `CLOSED`, `CANCELLED`; other transitions return `409`
  `CAMPAIGN_STATE_CONFLICT`.
- A campaign with any non-reversed contribution receipt cannot be cancelled; it returns
  `409` `CAMPAIGN_HAS_CONTRIBUTIONS` and must be closed. Receipt creation itself is E3.
- Activation does not require the start date to have arrived. Contribution receipts are
  still limited to payment dates inside `[startDate, endDate]`; an `ACTIVE` campaign whose
  end date has passed stays `ACTIVE` until closed but accepts no new receipts.
- Target and suggested amounts are positive whole VND when present; the suggested amount is
  never a debt. No derived totals are returned yet; statistics are E4.
- Default order is `startDate` descending with an `id` tie-breaker; sort fields are `name`,
  `startDate`, `endDate`, `status`, and `createdAt`.

## Access And Pagination

- Every operation declares `security: []` for the current `permitAll` development behavior
  and records the future requirement in `x-target-security` (`ACCOUNT_ADMIN` or `STAFF`,
  FR-AUTH-014). A6 replaces the runtime rule.
- Paginated responses use the documented flat shape
  `{ items, page, size, totalElements, totalPages }` from `docs/architecture/api.md`.
- `400` covers malformed requests, `401`/`403` are target-after-A6 behavior, `404` covers a
  missing resource, `409` covers temporal overlap and lifecycle conflicts, and `422` covers
  request validation.

## Review Decisions

The project owner accepted the recommended answers when approving PR #12:

1. Closing an open-ended rate stays allowed even after a charge used it; charges snapshot the
   rate, so no extra "unused rate" restriction is added.
2. `updateContributionCampaign` stays restricted to `DRAFT`; ACTIVE descriptions and amounts
   are immutable so they keep matching recorded receipts.
3. Cancellation takes no reason because the schema has no cancel-reason field. Add one with a
   later migration only if an audit reason becomes a requirement.
4. `effectiveMonth` remains the rate lookup filter for E2.

## Verification

Contract tests from the repository root:

```sh
python -m unittest discover -s contracts/tests -v
```

31 contract tests pass, including the 8 E1 tests for operation ids, target security, filter
sets, conflict/validation responses, month-boundary rules, rate ranges, campaign payloads,
status enums, and flat pagination.

Backend on PostgreSQL 18 (isolated `bluemoon_test` database on the Compose instance):

```powershell
$env:SPRING_DATASOURCE_URL='jdbc:postgresql://127.0.0.1:5433/bluemoon_test'
$env:JAVA_TOOL_OPTIONS='-Duser.timezone=UTC'
.\scripts\backend.ps1 verify
```

83 unit/web tests and 88 integration tests pass, including 6 fee-rate unit, 6 fee-rate web,
7 campaign unit, 5 campaign web, 2 `FeeRateIT`, 3 `CampaignIT`, and the updated
`DatabaseSchemaIT` sequential V1→V2→V3→V4 upgrade.

Frontend from `frontend/`: `npm run typecheck`, `lint`, `format:check`, `test`, and `build`
all pass. 161 Vitest tests pass, including the 20 new E1 API, validation, list, and action
dialog cases.
