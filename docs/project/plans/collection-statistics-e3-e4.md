# Lane E3–E4 — Receipts, Contributions And Statistics

Implemented 2026-12-13 on behalf of lane E (E3: htran; E4: Nguyễn Huy Hoàng).
Suggested reviewers: Khánh Phùng (C, household/occupancy bridge) and Hùng Lâm (B).
Requirements: US-FEE-003/004/005, FR-FEE-007 to FR-FEE-012, FR-STAT-001/002, ADR-008.
No Flyway migration was needed: `payment_receipt`, `payment_allocation`,
`payment_receipt_reversal`, `contribution_receipt` and `contribution_receipt_reversal`
already exist in `V3__create_fee_collection_schema.sql`.

## Contract

Ten operations in `contracts/openapi.yaml`, covered by
`contracts/tests/test_collection_contract.py`:

| Operation | Path |
| --- | --- |
| list/create/get/reverse payment receipt | `/api/v1/payment-receipts[/{id}[/reverse]]` |
| list/create/get/reverse contribution receipt | `/api/v1/contribution-receipts[/{id}[/reverse]]` |
| mandatory-fee statistics | `GET /api/v1/statistics/mandatory-fees` |
| contribution statistics | `GET /api/v1/statistics/contributions` |

All require `ACCOUNT_ADMIN` or `STAFF`. Receipts are immutable; a receipt can be
reversed exactly once with a reason (ADR-008).

## Decisions

1. **Actor.** The collector and the reverser always come from the signed-in account
   (`CurrentActor`). The request bodies have no `collectedBy`, and extra properties
   are rejected, so a client cannot forge the actor. A request without an
   authenticated actor is `401`.
2. **Partial and multi-line payments.** One payment receipt allocates amounts to one
   or more `ACTIVE` mandatory charges. The sum of the allocations must equal
   `totalAmount` (`ALLOCATION_TOTAL_MISMATCH`). An allocation may not exceed the
   charge's outstanding amount (`ALLOCATION_EXCEEDS_OUTSTANDING`) and a void charge
   cannot be paid (`CHARGE_NOT_PAYABLE`).
3. **Concurrency.** Creating a receipt locks the allocated charges
   (`FOR UPDATE ORDER BY id`) before computing net-paid, so two concurrent full
   payments yield one `201` and one `409`. Reversal is serialised by the
   one-reversal-per-receipt constraint (`RECEIPT_ALREADY_REVERSED`). Both cases are
   covered by PostgreSQL integration tests.
4. **Contribution receipts.** The request names a household; the system resolves the
   `household_occupancy` that covers the paid business date (Asia/Ho_Chi_Minh) and
   stores its id and apartment. The campaign must be `ACTIVE`
   (`CAMPAIGN_NOT_ACTIVE`), the date inside the campaign period
   (`CONTRIBUTION_OUTSIDE_CAMPAIGN_PERIOD`), and the household must occupy an
   apartment that day (`CONTRIBUTION_OUTSIDE_OCCUPANCY`). Lane E reads household data
   through a plain-SQL bridge (`CollectionReferenceRepository`), not lane C/B classes.
5. **`paidAt`.** Defaults to now; a value more than five minutes in the future is
   rejected.
6. **Statistics** are computed from the transactional tables, never stored. Net paid
   ignores reversed receipts; void charges are excluded. `collectionRate` is
   `netCollected / amountDue` rounded HALF_UP to four decimals, or `null` when nothing
   is due. Contribution statistics list every `ACTIVE`/`CLOSED` campaign (zero rows
   included) plus any campaign with counted receipts.

## Backend

Packages `vn.bluemoon.fee.collection` (dto, repository, reference bridge, services,
controllers) and `vn.bluemoon.fee.statistics`. `FeeException` gained `unprocessable`,
`conflict` and `unauthenticated` factories; `SecurityConfig` protects the three new
path groups.

## Frontend

| Route | Screen |
| --- | --- |
| `/billing`, `/billing/new` | Billing cycles and the confirmation wizard: month → preview (rates, totals, warnings, apartments) → due date → confirm. Blocked on `APARTMENT_WITHOUT_OWNER`. |
| `/charges` | Mandatory-charge list with month, fee and payment-status filters. |
| `/payment-receipts`, `/payment-receipts/new` | Receipt list with filters and a reasoned reverse dialog; multi-line entry that picks collectable charges, pre-fills the outstanding amount, totals the lines and blocks over-collection. |
| `/contribution-receipts`, `/contribution-receipts/new` | Contribution list, entry (active campaign, household picker) and reverse dialog. |
| `/statistics` | Collection rate by month and fee type, plus contributions per campaign with target progress. |

New shared UI is limited to `lib/ui/PageNav` and `lib/ui/QueryState`; no new
dependency or component library was added. New server error codes have Vietnamese
messages in `lib/api/errors.ts`.

## Verification (2026-12-13, PostgreSQL 18.7)

- Contract tests: 52 passed (43 existing + 9 new).
- Backend unit and web tests for E3/E4: 22 unit and 11 web tests.
- PostgreSQL integration tests: `PaymentReceiptIT` (5, including the two concurrency
  races), `ContributionReceiptIT` (3), `FeeStatisticsIT` (3).
- Frontend: lint, typecheck, `format:check`, build, and 233 Vitest tests passed.

## Remaining

- Lane review of this slice.
- Real operating fee rates are a leader decision; no rate has been entered.
- Receipt printing/export is not part of the PRD scope and was not implemented.
