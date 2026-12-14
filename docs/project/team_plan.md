# Team Feature Plan

## Status

Created 2026-11-14. This plan assigns the five team members to feature lanes under [ADR-003](../architecture/decisions.md): one owner per lane delivers the contract, backend, frontend, tests, and documentation, and a reviewer from another lane approves each PR. Flyway migrations `V1`–`V3` already create all 22 approved tables, so no lane needs a new migration initially. If a lane later needs DDL, reserve the next version through the migration ledger in [`database_schema.md`](../architecture/database_schema.md).

**Closed 2026-12-14:** all five lanes are delivered and v1.0 is accepted as final ([ADR-015](../architecture/decisions.md)); this plan is kept as the historical record.

Members are mapped to lanes as of 2026-11-15; lane B is the owner of the completed apartment slice.

## Member Assignment

| Member | Lane | Scope |
| --- | --- | --- |
| Việt Hưng | A | Account and authentication |
| Hùng Lâm | B | Apartment ownership and occupancy (completed apartment slice) |
| Khánh Phùng | C | Person and household core (critical path) |
| Nguyễn Huy Hoàng | D + E4 | Temporary absence and residence, statistics (E4) |
| htran | E1–E3 | Fee rates, contribution campaigns, billing, and collection |

Lane E is split by milestone rather than by feature: E1–E3 (rates, campaigns, billing, collection) stay with one owner because invariants 5–10 are inseparable, while E4 (statistics) pairs with the light lane D for workload balance. Each PR is reviewed by the owner of a different lane; suggested pairs are A↔B, C↔E1–E3, and (D+E4)↔B.

## Lane Overview

| Lane | Feature | Tables (current or planned) | Primary requirements | Cross-row invariants |
| --- | --- | --- | --- | --- |
| A | Account and authentication | `account`, `account_activation_token`, `refresh_session`, `account_status_event` | US-AUTH-001…004, FR-AUTH-001…014, ADR-004/005/006/009 | — |
| B | Apartment ownership and occupancy | `apartment` (slice complete), `apartment_ownership`, `household_occupancy` | US-APT-001 remainder, FR-APT-002…004, FR-SEARCH-002, ADR-007/011 | 3, 4 |
| C | Person and household core | `person`, `household`, `household_membership`, `household_head_term` | US-RES-001, US-POP-001, FR-RES-001…004, FR-SEARCH-001, ADR-007 | 1, 2 |
| D | Temporary absence and residence | `temporary_absence`, `temporary_residence` | US-POP-002/003, FR-RES-005…007, ADR-007 | — |
| E | Fees, collection, and statistics | `fee_rate`, `billing_cycle`, `mandatory_charge`, `payment_receipt`, `payment_allocation`, `payment_receipt_reversal`, `contribution_campaign`, `contribution_receipt`, `contribution_receipt_reversal` | US-FEE-001…003, US-PAY-001, US-STAT-001, FR-FEE/PAY/STAT-*, ADR-008 | 5–10 |
| F (v2.0) | Vehicles and parking | Planned V8: `vehicle`, `vehicle_registration`, `vehicle_fee_rate`, `parking_charge`; shared `payment_allocation` change | US-V2-001, FR-V2-001 through FR-V2-003, FR-V2-005 through FR-V2-007, ADR-016/018 | 11, 12, 14, 15 |
| G (v2.0) | Utility notices and charges | Planned V8: `utility_notice`, `utility_charge`; shared `payment_allocation` change | US-V2-002, FR-V2-004, FR-V2-008 through FR-V2-011, ADR-017/018 | 13–15 |

Invariant numbers refer to the cross-row transaction invariants in [`database_schema.md`](../architecture/database_schema.md). The project owner confirmed htran will execute and self-review lanes F and G under a v2-only exception approved on 2026-12-14; contract and CI tests remain mandatory.

## Lane A — Account And Authentication

**Milestones:**

1. **A1 — Decision packet (no code).** Draft the open decisions for the project leader, then record the accepted result as a new ADR and update PRD sections 9.2–9.3: password policy; access-token and refresh-session lifetimes and rotation window; email provider, local testing approach, and send-failure handling; whether password recovery is required (PRD open question 1). Completed 2026-11-15: the leader decided directly and [ADR-012](../architecture/decisions.md) records the password policy, token lifetimes, Gmail delivery, send-failure handling, and self-service reset.
2. **A2 — Contract.** Add `Accounts` and `Auth` tags to `contracts/openapi.yaml`: `issueStaffAccount`, `listAccounts`, `disableStaffAccount`, `restoreStaffAccount`, `sendReplacementActivationLink`, `activateAccount`, `login`, `refresh`, `logout`, `getCurrentAccount` (`/api/v1/me`), `updateMyProfile`, `changeMyPassword`, `requestPasswordReset`, `resetPassword` (ADR-012). The ADR-006 bootstrap exposes no public endpoint.
3. **A3 — Backend bootstrap (ADR-006).** Backend-only enable/email configuration, empty-store guard inside one transaction, exactly one pending `ACCOUNT_ADMIN`, post-commit event to the email adapter, operator-only recovery command that rotates the pending token while no activated administrator exists. Logs never contain passwords, raw tokens, or mail credentials.
4. **A4 — Backend auth core.** Administrator-issued staff accounts; activation tokens stored only as hashes with 24-hour single-use validity and replacement invalidation; login with short-lived JWT access tokens and rotating refresh sessions with reuse detection and family revocation; disable/restore with actor, time, and reason and session revocation; self profile update and password change revoking other sessions.
5. **A5 — Frontend auth.** Login page; public activation route outside the shell; administrator screens (issue account, staff list with disable/restore); personal profile and password change. Record the frontend authentication-state and token-storage decision in [`frontend.md`](../architecture/frontend.md) before implementation.
6. **A6 — System-wide protection.** Replace every temporary `permitAll` lane rule in `SecurityConfig` with guards per FR-AUTH-014.

**Dependencies:** none; A1 starts immediately.

**Definition of done:** acceptance criteria in PRD sections 9.2–9.3 verified through the real flow, including the 24-hour boundary, canonicalized duplicate email, replacement invalidation, expired/used links, concurrent activation, pending-account denial, bootstrap idempotence under concurrent starts, and a controlled email-delivery check.

## Lane B — Apartment Ownership And Occupancy

**Milestones:**

1. **B1 — Contract.** `POST /api/v1/apartments/{id}/owner-transfer` (close the current ownership and insert the new one in one transaction without a coverage gap; the new owner must have email and CCCD); `GET /api/v1/apartments/{id}/ownership-history`; `POST /api/v1/apartments/{id}/occupancy` (`OWNER_OCCUPIED` or `TENANT` with a start date) and `POST .../occupancy/{id}/end`; derived `occupancyStatus` (`VACANT|OWNER_OCCUPIED|TENANT`), `currentOwner`, and `currentHousehold` on `ApartmentResponse`; `ownerId`/`householdId` list filters; update `createApartment` once the initial-owner rule (invariant 3) becomes enforceable.
2. **B2 — Backend ownership.** Two-step transfer in one locked transaction; the `WITHOUT OVERLAPS` constraint is the final concurrency guard; `409` for retired apartments.
3. **B3 — Backend occupancy.** `OWNER_OCCUPIED` requires the apartment owner to be a household member at the start date (invariant 4); ending occupancy restores derived vacancy; no hard delete.
4. **B4 — Frontend.** Apartment detail page with ownership history and transfer dialog, occupancy assignment and ending, three-value status chips, and owner/household list filters.

**Dependencies:** B2 needs the C1 person slice; B3 needs the C2–C3 household core. Only B1 runs in wave 1.

**Definition of done:** integration tests prove gapless transfer, overlap rejection (`409`), OWNER_OCCUPIED invariant enforcement, and owner/household filtering; frontend list and detail flows updated with tests.

## Lane C — Person And Household Core

Critical path: B2/B3 and D2 wait on this lane.

**Milestones:**

1. **C1 — Person slice ([plan approved](plans/person-slice.md)).** Contract-first `/api/v1/people` with `listPeople`, `getPerson`, `createPerson`, `updatePerson`, `archivePerson`, `restorePerson`; backend package `vn.bluemoon.person` with the deterministic `search_name` normalizer (trim, lowercase, strip Vietnamese diacritics via NFD, map `đ` to `d`, collapse whitespace), unique-when-present CCCD, and normalized email; frontend `features/person` mirroring the apartment slice; promote `PageMetadata` to shared code (`vn.bluemoon.common.dto`, `src/lib/api/types.ts`).
2. **C2 — Household contract.** `POST /api/v1/households` (household + head + initial members in one transaction), `POST /api/v1/households/{id}/members` (a person belongs to at most one household at a time; ending a prior membership on transfer), `POST .../members/{id}/end`, `POST .../head/transfer`, `POST /api/v1/households/{id}/close` (only when membership and occupancy have ended), and list/filter operations.
3. **C3 — Backend household core.** Invariants 1–2 enforced in locked transactions: every active household has exactly one head whose term is covered by membership (temporal FK), the head has normalized email and CCCD, and membership periods never overlap across households.
4. **C4 — Frontend households.** List (identified by current apartment and head; placeholder until B3 lands), create form, member management, head transfer, household close.

**Dependencies:** none; C1 starts immediately.

**Definition of done:** integration tests cover membership overlap (`409`), uncovered head term rejection, head without email/CCCD (`422`), closing a household with active relationships (`409`), and accent-insensitive trigram name search.

## Lane D — Temporary Absence And Residence

**Milestones:**

1. **D1 — Contract and export decision.** Operations `registerTemporaryAbsence`, `endTemporaryAbsence`, `cancelTemporaryAbsence`, the residence equivalents, and list/filter by person, household, status, and date range. Draft PRD open question 4 for the leader: whether FR-RES-007 requires an authority export and in which format, before implementing one.
2. **D2 — Backend.** Absence belongs to a current household member; non-cancelled periods never overlap for one person; `ENDED` requires `actual_end_date`; cancellation stores `cancelled_at`. Temporary residence covers an existing occupancy through the temporal FK on `(household_id, apartment_id, effective_period)` and never creates membership (FR-RES-006).
3. **D3 — Frontend.** Registration dialogs from person/household pages, status-filtered lists, and confirmed end/cancel actions.

**Dependencies:** D2 needs C3 (membership) and B3 (occupancy); code starts in wave 3, D1 in wave 1.

**Definition of done:** integration tests cover temporal FK coverage violations, per-person overlap rejection, lifecycle consistency, and (if approved) the export format.

## Lane E — Fees, Collection, And Statistics

**Milestones:**

1. **E1 — Two independent slices.** `fee_rate`: effective-dated, non-overlapping rates (`SERVICE_FEE` 2,500–16,500; `MANAGEMENT_FEE` at least 7,000), no rate seeding. `contribution_campaign`: `DRAFT`/`ACTIVE`/`CLOSED`/`CANCELLED` lifecycle, date range, optional target and suggested amounts, cancellation only before any non-reversed receipt.
2. **E2 — Billing (needs B2).** `previewBillingCycle` (not persisted) and `confirmBillingCycle` (month + due date), idempotent on unique `billing_month`; the owner on the first calendar day is the debtor; charges snapshot area, rate, and owner; `amount_due` is area × rate rounded to whole VND with `HALF_UP`; every non-retired apartment receives both charges, including vacant ones; voiding requires no effective allocation; a replacement charge links to the voided charge.
3. **E3 — Collection (needs E2).** `createPaymentReceipt` (cash/bank transfer, payer-name snapshot, optional payer person, allocation lines) and `reversePaymentReceipt`; locked-charge validation that allocation lines equal the receipt total and never overpay; partial and multi-receipt payment allowed; receipt numbers from the `PAY-`/`CON-` sequences; one reversal per receipt reopening balances; contribution receipts bounded by campaign dates and occupancy coverage.
4. **E4 — Statistics and frontend.** Due, net collected, outstanding, and collection rate by month and fee type excluding reversed receipts; net contributions by campaign and time range; frontend billing confirmation wizard, multi-line receipt entry, and statistics dashboard.

**Dependencies:** B2 → E2 → E3; E1 has none and starts immediately.

**Definition of done:** integration tests cover `HALF_UP` rounding, idempotent confirmation, overpayment and allocation-sum rejection, reversal accounting, and contribution receipts outside campaign or occupancy windows (`422`). The leader must approve operational rates (PRD open question 3) before the first confirmed cycle.

## Lane F — Vehicles And Parking (v2.0)

**Owner:** htran (confirmed by the project leader on 2026-12-14).

**Review:** htran self-review under the approved v2-only exception.

**Milestones:**

1. **F1 — Contract.** Define vehicle registration, per-vehicle rate, parking preview/confirmation,
   charge listing, and void/replacement operations in `contracts/openapi.yaml`.
2. **F2 — Backend.** Implement temporal vehicle registration, rate validity, owner snapshots,
   full-month charging, and idempotent generation with PostgreSQL integration coverage.
3. **F3 — Frontend.** Implement vehicle/rate management and parking preview, confirmation, and
   charge-history screens.

**Dependencies:** household/occupancy boundaries from lanes B/C and shared receipt allocation
changes from lane E. Use documented service interfaces; do not access another lane's repositories.

## Lane G — Utility Notices And Charges (v2.0)

**Owner:** htran (confirmed by the project leader on 2026-12-14).

**Review:** htran self-review under the approved v2-only exception.

**Milestones:**

1. **G1 — Contract.** Define notice create/list/get/void/replace, charge listing, utility
   statistics, and resident read-model operations in `contracts/openapi.yaml`.
2. **G2 — Backend.** Implement exact-amount posting, one active notice per business key,
   idempotent replacement chains, owner snapshots, and receipt integration with PostgreSQL tests.
3. **G3 — Frontend.** Implement notice entry and correction, utility charge/history views,
   statistics, and the read-only informational resident-portal view.

**Dependencies:** apartment/owner boundaries from lane B and shared receipt allocation changes
from lane E. The feature domains are independent, but htran owns both lanes, so the execution plan
sequences them after the shared collection foundation.

## Delivery Waves

| Wave | Work | Lane |
| --- | --- | --- |
| 0 | Merge `codex/apartment-backend-slice` into `main` | B |
| 1 (parallel, start now) | A1 decision packet · C1 person slice · E1 fee rates and campaigns · B1 + D1 contracts | A · C · E · B+D |
| 2 | A2–A4 auth backend · C2–C3 household core · E2 billing | A · C · E |
| 3 | B2–B3 ownership and occupancy · D2 temporary records · E3 collection | B · D · E |
| 4 | A5–A6 auth frontend and guards · B4 · C4 · D3 · E4 | all |

## Coordination Rules

1. Contract-first per slice: PR against `contracts/openapi.yaml`, reviewed by another lane's owner, before implementation.
2. One coherent increment per PR, CI green, conventional commits; the integration coordinator rotates per milestone — Khánh Phùng (lane C) coordinates wave 1 because lane C is the critical path.
3. Cross-feature access goes through documented service interfaces only; never another feature's repository or entities.
4. Each lane temporarily adds a commented `permitAll` rule for its paths in `SecurityConfig` until A6 replaces them with JWT guards per FR-AUTH-014.
5. Never infer an open product decision — route it through the project leader first (see below).

## Open Decision Routing

| Decision | Owning lane | Blocks |
| --- | --- | --- |
| Password policy, token lifetimes, password recovery, email provider and send-failure handling | A — decided 2026-11-15 in [ADR-012](../architecture/decisions.md) | Nothing; A1 complete |
| Operational fee rates before the first billing cycle | E — decided 2026-12-13 in [ADR-014](../architecture/decisions.md) | Nothing |
| FR-RES-007 authority export format | D — decided 2026-12-13 in [ADR-013](../architecture/decisions.md) | Nothing |
| Endpoint shapes and screen flows | Each lane via its contract PR | That slice's implementation |
| v2.0 car parking fee wording | — | Decided 2026-12-14: 1,200,000 VND/vehicle/month, recorded in PRD §6.4 |
