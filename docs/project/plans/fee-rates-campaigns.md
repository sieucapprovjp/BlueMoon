# Lane E1 — Fee Rates And Contribution Campaigns

Drafted 2026-12-12 by htran. Suggested reviewer: Khánh Phùng (lane C). Requirements:
US-FEE-001/003, FR-FEE-001/003/007, ADR-008. Schema: unchanged V2/V3; both tables already
exist in `V3__create_fee_collection_schema.sql`, so no migration is needed.

## Scope

This is the contract-first deliverable for E1, the two independent slices:

- `fee_rate`: effective-dated service and management rates with no overlap, no seeding,
  and no hard delete.
- `contribution_campaign`: lifecycle-managed voluntary campaigns that never create debt.

Billing cycles, mandatory charges, receipts, reversals, and statistics belong to E2–E4 and
are not part of this contract.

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

## Open Questions For Review

1. Closing an open-ended rate is allowed even after it has been used by a charge; charges
   snapshot the rate, so this is safe. Confirm no extra "unused rate" restriction is wanted.
2. `updateContributionCampaign` is restricted to `DRAFT`. Should the Management Board also
   edit descriptions or amounts of `ACTIVE` campaigns, or is draft-only acceptable?
3. Cancelling does not take a reason because the schema has no cancel-reason field. Add one
   via a later migration if an audit reason is required.
4. `effectiveMonth` was chosen as the rate lookup filter instead of a date range. Confirm it
   matches the rate-management screen before E2 consumes it.

## Verification

From the repository root with the contract-test dependencies installed:

```sh
python -m unittest discover -s contracts/tests -v
```

31 contract tests pass, including the 8 E1 tests for operation ids, security and target
security, filter sets, conflict/validation responses, month-boundary rules, rate ranges,
campaign payloads, status enums, and flat pagination. Implementation and integration tests
start after this contract is reviewed.
