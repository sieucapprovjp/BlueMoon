# Lane E2 — Billing Cycles And Mandatory Charges

Drafted 2026-12-12 by htran. Suggested reviewer: Khánh Phùng (lane C); the
apartment billing boundary also needs Hùng Lâm (lane B) sign-off. Requirements:
US-FEE-001/002, FR-FEE-001/002/004/005/006, FR-SEARCH-002, ADR-008. Schema:
both tables already exist in `V3__create_fee_collection_schema.sql`; implementation
adds Flyway `V5` only to relax actor columns until A6.

## Scope

This is the contract-first deliverable for E2, the monthly mandatory-billing
slice that follows E1 and depends on B2:

- `billing_cycle`: one confirmed cycle per month with a due date; preview is
  computed and never persisted.
- `mandatory_charge`: two immutable snapshots per non-retired apartment per
  month (service and management), including vacant apartments, with derived
  payment state, voiding, and one linked replacement.

Payment receipts, allocations, reversals, contribution receipts, and statistics
remain E3–E4 and are not implemented here. Charge responses already expose the
derived payment state because the allocation/reversal tables exist in V3.

## Implemented Decisions

The project owner approved these design choices before drafting:

1. E2 covers preview, confirm, list/get billing cycles, list/get charges, void,
   and replacement.
2. A non-retired apartment without an owner on the first calendar day is
   reported in preview warnings; confirmation rejects the whole cycle with
   `409 APARTMENT_WITHOUT_OWNER` instead of silently under-billing.
3. Repeating `confirmBillingCycle` for the same month returns the existing cycle
   with `200` and never creates duplicate charges; a different `dueDate` on the
   repeated call is ignored.
4. Flyway `V5` makes `billing_cycle.confirmed_by` and
   `mandatory_charge.created_by` nullable and relaxes the void-state check until
   A6 supplies authenticated actors. No fake account is seeded.
5. A replacement recomputes its snapshot from current data: the current
   apartment area, the effective rate for the billing month, and the owner on
   the first calendar day. It does not accept manual snapshot corrections.
6. Preview returns apartment lines and fee totals without pagination; the
   building size bounds the response.
7. Charge responses include `paidAmount`, `outstandingAmount`, and
   `paymentStatus` derived from non-reversed receipt allocations.

## Operations

| Operation | Method and path | Behavior |
| --- | --- | --- |
| `previewBillingCycle` | `GET /api/v1/billing-cycles/preview?month=` | Computes rates, fee totals, apartment lines, and warnings; persists nothing. |
| `confirmBillingCycle` | `POST /api/v1/billing-cycles` | Atomically creates the cycle and all charges; `201` on creation, `200` on a repeat month. |
| `listBillingCycles` | `GET /api/v1/billing-cycles` | Filters `monthFrom`/`monthTo`; default `billingMonth` descending with an `id` tie-breaker. |
| `getBillingCycle` | `GET /api/v1/billing-cycles/{id}` | Returns one cycle with active charge count and total amount due. |
| `listMandatoryCharges` | `GET /api/v1/mandatory-charges` | Filters `billingMonth`, `feeCode`, `status`, and `paymentStatus`; default `billingMonth` descending, then `apartmentCode`, `feeCode`, and `id` ascending. |
| `getMandatoryCharge` | `GET /api/v1/mandatory-charges/{id}` | Returns snapshot values and derived payment state. |
| `voidMandatoryCharge` | `POST /api/v1/mandatory-charges/{id}/void` | Voids an active charge only when no non-reversed allocation remains. |
| `createReplacementCharge` | `POST /api/v1/mandatory-charges/{id}/replacement` | Recreates one voided charge from current data and links `replacesChargeId`. |

## Billing Rules

- `month` and `dueDate` are calendar dates in `Asia/Ho_Chi_Minh`; `month` is
  the first day of the month and `dueDate` is on or after it.
- Confirmation requires an effective rate for both `SERVICE_FEE` and
  `MANAGEMENT_FEE`; otherwise it returns `409 FEE_RATE_MISSING`.
- Every non-retired apartment receives both charges, including vacant ones.
  The debtor is the owner whose ownership period contains the first calendar
  day of the month; mid-month owner changes do not prorate or transfer charges.
- Each amount is the apartment-area snapshot multiplied by the rate snapshot
  and rounded HALF_UP to whole VND. Snapshot values are never rewritten after
  confirmation.
- A charge can be voided only while it is `ACTIVE` and has no allocation from a
  non-reversed receipt. Voiding retains the original row and exposes
  `voidedAt` and `voidReason`.
- A voided charge may be replaced once. The replacement is `ACTIVE`, preserves
  the same cycle, apartment, and fee code, and links the voided charge through
  `replacesChargeId`.
- `paymentStatus` is `PAID` when nothing is outstanding, `OVERDUE` when an
  amount is outstanding and the current building date is after the due date,
  `PARTIALLY_PAID` when some amount was collected, and `UNPAID` otherwise.

## Access And Pagination

- Every operation declares `security: []` for the current `permitAll`
  development behavior and records the future requirement in
  `x-target-security` (`ACCOUNT_ADMIN` or `STAFF`, FR-AUTH-014). A6 replaces the
  runtime rule.
- Paginated responses use the documented flat shape
  `{ items, page, size, totalElements, totalPages }`.
- `400` covers malformed requests, `401`/`403` are target-after-A6 behavior,
  `404` covers a missing resource, `409` covers billing preconditions and
  lifecycle conflicts, and `422` covers request validation.
- Sort fields and page size follow the shared allowlist rules; unsupported
  fields and sizes outside 1–100 return `422`.

## Conflict Codes

| Code | Status | Meaning |
| --- | --- | --- |
| `FEE_RATE_MISSING` | `409` | No effective rate for one of the two fixed fee types in that month. |
| `APARTMENT_WITHOUT_OWNER` | `409` | A non-retired apartment has no owner on the first calendar day; details list apartment codes. |
| `CHARGE_ALREADY_VOID` | `409` | The charge is already void. |
| `CHARGE_HAS_EFFECTIVE_ALLOCATION` | `409` | A non-reversed receipt allocation still applies to the charge. |
| `CHARGE_NOT_VOID` | `409` | Replacement was requested for an active charge. |
| `CHARGE_ALREADY_REPLACED` | `409` | The voided charge already has a replacement. |

## Schema And Actor Decision

`V3` already defines `billing_cycle` and `mandatory_charge`, including the
partial unique active charge on `(billing_cycle_id, apartment_id, fee_code)`,
the unique `billing_month`, and the one-replacement rule. Implementation adds
`V5__relax_billing_actor_constraints.sql` to match the `V4` precedent:

- `billing_cycle.confirmed_by` and `mandatory_charge.created_by` become
  nullable; A6 backfills and guards them.
- The void-state check continues to require `voided_at` and a nonblank
  `void_reason` for a `VOID` charge but allows `voided_by` to stay null until
  A6.

`docs/architecture/database_schema.md` and `DatabaseSchemaIT` are updated with
the migration in the implementation PR.

## Apartment Boundary

`vn.bluemoon.apartment` does not yet publish a cross-feature read interface, and
the lane rule forbids importing another feature's entity or repository. E2
therefore adds a read-only bridge inside its own feature, following the accepted
D2 precedent, and documents it for replacement when lane B publishes one:

| Method | Owner | Behavior |
| --- | --- | --- |
| `nonRetiredApartmentsOn(LocalDate)` | E2 bridge | Returns id, code, area, and owner-on-date for every non-retired apartment; owner is nullable. |
| `billingSubject(UUID, LocalDate)` | E2 bridge | Returns one apartment snapshot or empty when it does not exist. |
| `lockSubject(UUID)` | E2 bridge | Key-share lock used by replacement before recomputing a snapshot. |

The bridge uses plain SQL against the approved V2 tables and returns plain
records; it imports no apartment entity or repository. Lane B should confirm
this temporary boundary or publish its own service.

## Open Questions For Review

1. Operational fee rates before the first real confirmation remain the leader's
   decision (PRD open question 3); neither contract nor implementation seeds a
   rate.
2. E2 accepts any first-of-month `month`, including past and future months.
   PRD does not restrict them; the reviewer should confirm before the
   implementation tightens the rule.
3. The lane E bridge above needs lane B sign-off; if B publishes a reference
   service first, E2 consumes it instead.
4. Replacement recomputes from current data. Manual snapshot correction would
   require a future contract change.

## Verification

Contract tests from the repository root:

```sh
python -m unittest discover -s contracts/tests -v
```

40 contract tests pass, including the 8 E2 tests for operation ids, security and
target security, filter sets, conflict/validation responses, idempotent
confirmation, preview lines and warnings, confirm payloads, charge payment
states, and flat pagination. Implementation and integration tests start after
this contract is reviewed.
