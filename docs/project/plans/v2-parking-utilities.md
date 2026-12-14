# v2.0 — Parking Fees And Utility Charges Plan

## Status And Ownership

- Drafted and decided 2026-12-14. Decisions D1–D8 are approved by the project owner, and the
  requirement change is recorded in PRD §5.2/§6.4/§8.7/§9.7–9.8 and ADR-016 through ADR-018.
  Implemented on branch `feature/v2-fee-management` (2026-12-14) and awaiting leader review;
  see [Implementation Record](#implementation-record). The plan still needs a merged PR.
- Owner: to be assigned by the project leader (suggested: lane F and lane G under
  [`team_plan.md`](../team_plan.md), see [Lanes And Waves](#lanes-and-waves)).
- Requirements: `US-V2-001`, `US-V2-002`, `FR-V2-001` through `FR-V2-011`
  ([PRD](../../product/prd.md) §5.2, §6.4, §8.7, §9.7–9.8).
- Sources: [PRD](../../product/prd.md), [use cases](../../product/use_cases.md),
  [decisions](../../architecture/decisions.md), [database schema](../../architecture/database_schema.md),
  [API rules](../../architecture/api.md), [OpenAPI](../../../contracts/openapi.yaml).
- Governing rules: PRD §15 — "Do not implement v2.0 requirements as part of v1.0 unless the PRD
  is changed first" and "Do not invent domain fields, payment rules, statistics, permissions".
  Every milestone below therefore starts with a documentation change, not with code.

## Baseline

v1.0 is implemented on `main` across lanes A–E. The v2.0 scope is approved (PRD §5.2), so the
gate in [Milestone W0](#milestone-w0--requirement-change-gate-blocks-everything) is closed and
contract work may start.

Two repository facts the plan depends on:

1. **Open question 5 is answered (2026-12-14).** The project owner confirmed the car parking fee
   is **1,200,000 VND/vehicle/month**; PRD §6.4 records the confirmed amount, `FR-V2-003` is
   clarified, and the open question is closed. The car rate no longer blocks the contract.
2. **The migration ledger is behind the working tree.** `V7__add_household_representative_accounts.sql`
   exists but the [Migration Reservation Ledger](../../architecture/database_schema.md) ends at
   `V6`. That row must be added when `V7` merges, and the first v2 migration then reserves the
   next free number (`V8`). Do not reuse or renumber `V7`.

## Milestone W0 — Requirement Change Gate (Blocks Everything)

Owner: project leader, with the plan owner drafting the text. **Complete 2026-12-14.**

1. ~~**Resolve PRD open question 5** (car parking fee amount)~~ — done: confirmed
   1,200,000 VND/vehicle/month in PRD §6.4, `FR-V2-003` clarified, §13 risk and §14 question 5
   updated.
2. ~~**Rewrite PRD release scope**~~ — done: §5.2 is now the approved v2.0 scope, `US-V2-001`/
   `US-V2-002` carry acceptance criteria with `Must (v2.0)`, and `FR-V2-005` through `FR-V2-011`
   were added in §8.7. Flows are recorded in §9.7–9.8.
3. ~~**Record ADRs**~~ — done: ADR-016 (parking model), ADR-017 (utility notices), ADR-018
   (multi-family receipts) are accepted.
4. ~~**Update `use_cases.md` and `use_case_diagram.puml`**~~ — done: the v2.0 section is marked
   approved and remains visually separated from v1.0.
5. **Update `tasks.md`** with the lane F/G items — added on 2026-12-14.

**Exit criterion:** satisfied. The PRD, ADRs, and use cases describe v2.0 behavior with no open
blocker, so contract work (W1) may start.

## Decision Packet For The Project Leader

All eight decisions were answered by the project owner (htran) on 2026-12-14. They are recorded
as ADR-016, ADR-017, and ADR-018. No decision below still blocks a milestone; the remaining gate
is the PRD text change itself (W0 items 2–5).

| # | Decision | Answer (2026-12-14) |
| --- | --- | --- |
| D1 | Exact car parking fee intended by `1.200.000 nghìn đồng/xe/một tháng` | **1,200,000 VND/vehicle/month** (1.2 million, not 1.2 billion); PRD §6.4 and `FR-V2-003` updated |
| D2 | Who owes a parking fee | **The apartment owner**, following ADR-008. The charge snapshots the apartment, its owner on the first day of the month, and the household occupancy that identifies the apartment |
| D3 | Utility charge basis | One notice per apartment, provider, utility type, and service month, entered by staff, **storing meter readings**; no building-wide split and no provider integration |
| D4 | Combined receipts | **One receipt may settle mandatory, parking, and utility charges**; contribution receipts stay separate (`FR-PAY-005` intent preserved) |
| D5 | Mid-month proration | **No proration**: a vehicle active on the first day of the month is billed for the full month (mirrors invariant 5) |
| D6 | Vehicle identity and limits | Plate normalized (uppercase, no spaces) and **unique system-wide while active**; `MOTORCYCLE`/`CAR`; **no per-household cap** |
| D7 | When utility charges are posted | **On notice entry**, idempotent on `(apartment, utilityType, serviceMonth, provider)`, independent of `billing_cycle` confirmation |
| D8 | Resident-portal visibility | **Read-only parking and utility charges** in the ADR-019 portal, extending `FR-AUTH-017`/`FR-AUTH-018` |

## Scope

In scope for v2.0:

- Vehicle registration for households (motorcycle, car) with temporal validity.
- Effective-dated per-vehicle parking rates for `MOTORCYCLE_PARKING` (70,000 VND/vehicle/month
  from `FR-V2-002`) and `CAR_PARKING` (1,200,000 VND/vehicle/month, confirmed 2026-12-14).
- Monthly parking charges generated from active registrations, with void and replacement.
- Utility notices and charges for `ELECTRICITY`, `WATER`, and `INTERNET` per apartment.
- Collection of the new charges through the existing receipt, allocation, and reversal flow,
  plus statistics for the new fee families.
- Frontend screens for all of the above and the resident-portal additions from D8.

Out of v2.0 (keep PRD §5.3 non-goals unless changed separately): provider integration, online
payment gateways, mobile app, government integration, and resident self-service registration.

## Target Data Model (`V8`+)

Sketch only; the approved shape is written into `database_schema.md` before the migration is
reserved. All tables follow existing conventions: `uuid` PK via UUIDv7, `timestamptz` audit
columns with `created_by`/`updated_by` where a human action exists, no hard deletes, and
temporal ranges guarded by `WITHOUT OVERLAPS` where overlap is invalid.

| Table | Purpose | Key constraints |
| --- | --- | --- |
| `vehicle` | One registered motorcycle or car | Normalized `plate_number`, `vehicle_type` in (`MOTORCYCLE`,`CAR`), unique plate while active |
| `vehicle_registration` | Temporal link vehicle → `household` and its covering `household_occupancy` | `valid_period WITHOUT OVERLAPS` per vehicle; registration only inside occupancy |
| `vehicle_fee_rate` | Effective-dated per-vehicle rate per code | `UNIQUE (fee_code, valid_months WITHOUT OVERLAPS)`; positive whole VND; no seeding; source amounts are `MOTORCYCLE_PARKING` 70,000 and `CAR_PARKING` 1,200,000 VND/vehicle/month |
| `parking_charge` | Monthly charge per active registration, owed by the apartment owner | Unique active charge on `(billing_cycle_id, vehicle_registration_id, fee_code)`; snapshots apartment, `owner_person_id` at month start, registration/household reference, rate, and amount; `ACTIVE`/`VOID`; `replaces_charge_id` |
| `utility_notice` | Provider notice for one apartment and service month | Unique `(apartment_id, utility_type, service_month, provider)`; positive amount; `reading_from`/`reading_to` when the utility is metered; append-only with a `VOID` correction path |
| `utility_charge` | Collectable charge derived from a notice, owed by the apartment owner | Unique active charge per notice; snapshots apartment, `owner_person_id` at posting, amount; `ACTIVE`/`VOID`; `replaces_charge_id` |

Schema decisions (closed 2026-12-14, recorded in ADR-018):

- **Allocation reuse (D4).** `payment_allocation.mandatory_charge_id` is a single `NOT NULL` FK.
  Add `charge_family` plus nullable `parking_charge_id`/`utility_charge_id` columns with a `CHECK`
  that exactly one family column is present, and make `mandatory_charge_id` nullable. One receipt,
  one reversal, and one statistics family stay intact.
- **Receipt numbering.** Reuse the `PAY` sequence so one receipt can pay any non-contribution
  family. No per-family numbering in v2.0.
- **Vehicle rates in `fee_rate`?** No. `fee_rate.rate_vnd_per_square_meter` is per m², so parking
  needs `vehicle_fee_rate` with `rate_vnd_per_vehicle`. Do not overload the existing column, and
  do not add parking codes to the `FeeCode` enum, which drives per-m² validation and the billing
  loop.
- **Parking debtor (D2).** The charge snapshots `owner_person_id` on the first day of the month,
  like `mandatory_charge`. The vehicle registration supplies the household/occupancy that
  identifies the billed apartment; the household is a reference, never the debtor.
- **No proration (D5).** Generation considers only registrations covering the first day of the
  month. Ending a registration mid-month does not refund or reduce the month's charge.
- **Notice uniqueness (D7).** Posting is immediate and idempotent; a corrected notice is voided
  and replaced rather than edited, matching the charge replacement pattern.

New cross-row invariants to add to `database_schema.md` (continue the numbering after 10):

1. A parking charge requires an active vehicle registration covering the first day of the
   billing month, the apartment/household occupancy of that day, and a non-retired apartment with
   an owner on that day. The charge snapshots that owner.
2. A parking charge amount equals the `vehicle_fee_rate` snapshot valid on the first day of the
   month; it is immutable after creation and is never prorated.
3. A utility charge requires a non-void notice and an active apartment owner on the posting date;
   it never exceeds the notice amount.
4. A charge from the new families is voidable only while no non-reversed allocation remains, and
   a replacement references a voided charge of the same family, month, and subject.
5. A reversed receipt contributes zero to every new statistic, and one receipt may allocate across
   mandatory, parking, and utility charges but never across a contribution receipt.

## Target API Contract

Draft operation list; final shapes are written in `contracts/openapi.yaml` first and reviewed by
another lane (contract-first rule). All operations declare `bearerAuth` and require
`ACCOUNT_ADMIN` or `STAFF`, except the resident-portal reads under D8. Collections reuse
`Page`/`Size`/`Sort` and the flat `PageMetadata` shape, with an explicit sort allowlist.

| Method | Path | Operation | Notes |
| --- | --- | --- | --- |
| GET | `/api/v1/vehicles` | `listVehicles` | Filter by household, apartment, type, active on date |
| POST | `/api/v1/vehicles` | `registerVehicle` | Vehicle + registration in one transaction |
| GET | `/api/v1/vehicles/{id}` | `getVehicle` | Includes current registration and household |
| PATCH | `/api/v1/vehicles/{id}` | `updateVehicle` | Plate/type only while the registration is open |
| POST | `/api/v1/vehicles/{id}/deregister` | `deregisterVehicle` | Closes the registration period, never deletes |
| GET/POST | `/api/v1/vehicle-fee-rates` | `listVehicleFeeRates`, `createVehicleFeeRate` | Month-bounded, no overlap |
| POST | `/api/v1/vehicle-fee-rates/{id}/close` | `closeVehicleFeeRate` | Same semantics as `closeFeeRate` |
| POST | `/api/v1/parking-charges/preview` | `previewParkingCharges` | Computed, not persisted |
| POST | `/api/v1/parking-charges/confirm` | `confirmParkingCharges` | Idempotent per month |
| GET | `/api/v1/parking-charges` | `listParkingCharges` | Filter by month, household, apartment, status |
| POST | `/api/v1/parking-charges/{id}/void` | `voidParkingCharge` | Reasoned, no effective allocation |
| GET/POST | `/api/v1/utility-notices` | `listUtilityNotices`, `createUtilityNotice` | Idempotent on apartment/type/month/provider |
| GET | `/api/v1/utility-notices/{id}` | `getUtilityNotice` | |
| POST | `/api/v1/utility-notices/{id}/void` | `voidUtilityNotice` | Reasoned; voids the derived charge too |
| GET | `/api/v1/utility-charges` | `listUtilityCharges` | Filter by month, apartment, type, status |
| POST | `/api/v1/utility-charges/{id}/void` | `voidUtilityCharge` | Reasoned, no effective allocation |
| GET | `/api/v1/statistics/parking-fees` | `getParkingFeeStatistics` | Due, net collected, outstanding, rate |
| GET | `/api/v1/statistics/utility-charges` | `getUtilityChargeStatistics` | Same metrics per utility type |
| GET | `/api/v1/resident/charges` | resident read model | Extends the ADR-019 portal (D8) |

`payment_receipt` stays the single collection entry point; its request gains the new allocation
targets from D4. Error mapping stays the existing scheme: `400 MALFORMED_REQUEST`,
`401`/`403` for access, `404 RESOURCE_NOT_FOUND`, `409` for overlap/state/immutability conflicts
(`PARKING_CHARGE_STATE_CONFLICT`, `VEHICLE_ALREADY_REGISTERED`, `UTILITY_NOTICE_DUPLICATE`), and
`422 VALIDATION_FAILED` for field, date, sort, or coverage problems.

## Backend Work

- Packages: `vn.bluemoon.vehicle` (registration + reference reads of household/occupancy through
  a narrow bridge, never another feature's repository), `vn.bluemoon.fee.parking`, and
  `vn.bluemoon.fee.utility`. Collection changes stay inside `vn.bluemoon.fee.collection`.
- Reuse the E2 pattern: date/month validation in the service, exclusion constraints authoritative
  in PostgreSQL, `JdbcTemplate` where generated ranges or month keys are involved.
- Generation transactions lock the month, read active registrations and posted notices, snapshot
  rate/amount/subject, and create charges atomically; confirmation is idempotent on the unique
  month key.
- Audit columns are written from the signed-in account (never nullable for new rows), matching
  the post-A6 rule in `database_schema.md`.
- `SecurityConfig` gets the new protected patterns; no `permitAll` development rule is added.

## Frontend Work

- `src/features/vehicle`: list with household/apartment filters, registration form, deregister
  dialog, plate validation mirroring the backend normalizer.
- `src/features/parking-fee`: rate list/create/close, monthly preview and confirm wizard,
  charge list with void and replacement.
- `src/features/utility-charge`: notice entry with readings, notice list, charge list with void.
- Extend `src/features/billing` (wizard and charge list), `src/features/payment-receipt`
  (allocation picker for the new families), `src/features/statistics` (two new panels), and the
  resident portal section (D8).
- Routes plus shell/navigation entries, HeroUI components only, Vietnamese copy, and the shared
  `lib/format` and `lib/api` boundaries.

## Lanes And Waves

Two new lanes keep the fee invariants with one owner and the household boundary reviewable:

| Lane | Scope | Suggested owner | Suggested reviewer |
| --- | --- | --- | --- |
| F | Vehicles, parking rates, parking charges, billing integration | htran (E1–E3 owner continues the fee model) | Hùng Lâm (B, household/apartment boundary) |
| G | Utility notices, utility charges, statistics and portal additions | Nguyễn Huy Hoàng (D + E4) | Khánh Phùng (C, household/occupancy coverage) |

Assignments are a recommendation; the project leader confirms them in W0.

| Wave | Work | Gate |
| --- | --- | --- |
| 0 | Decisions D1–D8, PRD scope change, ADR-016/017/018, use cases, ledger fix | Leader approves; PRD §15 rule satisfied |
| 1 (parallel) | Contract PRs for lane F and lane G; `contracts/tests` cases | Cross-lane review approval |
| 2 | Schema doc update, reserve `V8`, migration for the six tables + allocation change, `DatabaseSchemaIT` | Ledger entry merged; clean-schema and sequential upgrade pass |
| 3 (parallel) | Backend F and backend G with unit, web, and PostgreSQL integration tests | Wave 2 migrations merged |
| 4 (parallel) | Frontend F and frontend G | Wave 3 endpoints deployed locally |
| 5 | Statistics, resident portal, cross-lane flow test (`ParkingUtilityFlowIT`) | Waves 3–4 green |
| 6 | Review, docs, `tasks.md`, verification record | Both lanes' reviewers approve |

Lane G depends on lane F only for shared collection changes (D4); otherwise the lanes are
independent and can run in parallel after wave 2.

## Testing And Verification

Contract:

```sh
python -m unittest discover -s contracts/tests -v
```

Backend on PostgreSQL 18 (isolated `bluemoon_test` database, as recorded in earlier plans):

```powershell
$env:SPRING_DATASOURCE_URL='jdbc:postgresql://127.0.0.1:5433/bluemoon_test'
$env:JAVA_TOOL_OPTIONS='-Duser.timezone=UTC'
.\scripts\backend.ps1 verify
```

Frontend from `frontend/`: `npm run typecheck`, `npm run lint`, `npm run format:check`,
`npm test`, `npm run build`.

Required coverage:

- Contract tests for every new operation, security declaration, filter, and conflict response.
- Integration tests for registration overlap, mid-month rules (D5), generator idempotence,
  missing occupancy coverage, notice duplication, void/replacement chains, combined receipts,
  and reversals affecting the new statistics.
- `DatabaseSchemaIT` clean-schema plus sequential `V1` → … → `V8` upgrade.
- Frontend tests for validation helpers, list filters, wizard steps, and dialogs.

## Documentation Updates

- `docs/product/prd.md` — scope, stories, requirements, rates, open questions.
- `docs/product/use_cases.md` and `use_case_diagram.puml` — v2 use cases and actors.
- `docs/architecture/decisions.md` — ADR-016 through ADR-018.
- `docs/architecture/database_schema.md` — entities, invariants 11+, migration ledger `V7`/`V8`.
- `docs/architecture/api.md` — new route families and security notes.
- `docs/architecture/frontend.md` — new feature modules and the resident-portal extension.
- `docs/project/team_plan.md` and `docs/project/tasks.md` — lanes F/G, waves, backlog and done
  entries.
- `contracts/openapi.yaml` — the contract itself.

## Risks

| Risk | Impact | Response |
| --- | --- | --- |
| Car fee amount (resolved 2026-12-14 at 1,200,000 VND) is used inconsistently across PRD, contract, and rate defaults | Wrong charges | One confirmed value in PRD §6.4; contract and rate UI reuse it; keep amounts configurable and unseeded |
| Owner-liable parking charges are registered by a tenant household, so the payer and the registrant differ | Collection friction, disputed charges | Charge detail shows registrant household and billed owner; receipt payer fields stay free-text; UI copy states owner liability |
| Reusing `payment_allocation` for new families weakens ADR-008 invariants | Financial correctness regression | ADR-018 plus `CHECK` constraints and an integration test per invariant |
| Utilities arrive after the monthly cycle is confirmed | Partial months in reports | Charges keyed by service month, independent of cycle confirmation (D7) |
| New migrations conflict with in-flight `V7` work | Schema drift | Reserve `V8` in the ledger only after `V7` merges; never renumber |
| Scope creep toward provider integration | Missed date, unapproved scope | PRD §5.3 stays authoritative; provider integration needs a separate decision |

## Exit Criteria

The plan is complete when PRD §15 is satisfied (PRD and ADRs changed first), both lanes are
merged with green CI, `DatabaseSchemaIT` proves the `V8` upgrade on PostgreSQL 18, the four
verification command groups pass, the resident portal shows the new charges, and `tasks.md`
records the delivered work with a plan reference.

## Implementation Record

Delivered on `feature/v2-fee-management` in one pull request (base `3e2e99e`, the `main` head when
the work started). The order followed PRD → ADR-020 → database schema → OpenAPI → backend → tests
→ frontend → documentation.

Deviations from the plan above, each deliberate:

| Plan said | Delivered | Reason |
| --- | --- | --- |
| Packages `vn.bluemoon.vehicle` and `vn.bluemoon.utility` | `vn.bluemoon.fee.parking` and `vn.bluemoon.fee.utility` | Both lanes reuse the fee module's `FeeException`, actor and settlement rules; a separate root package would duplicate them. |
| Resident endpoint `/resident/charges` | Existing `/api/v1/resident/portal` gained `parkingCharges` and `utilityCharges` | One round trip and no new role rules; the portal remains read-only (FR-V2-011). |
| Standalone utility-charge void | Void and replacement happen on the notice; the charge follows it | A charge always mirrors exactly one notice (ADR-020), so a second void path could drift. |
| Parking confirmation may create the cycle | Confirmation requires an existing mandatory billing cycle (`409 BILLING_CYCLE_NOT_CONFIRMED`) | The parking batch shares the cycle's due date; creating a cycle implicitly would hide the mandatory-fee review. |
| Seed 70,000 VND (and the car rate) as defaults | No parking rate is seeded; staff enter both rates (`/parking-rates`) | FR-V2-006 forbids hardcoded or seeded values; `OperatingRateInitializer` is untouched. |

FR-V2-003 note: the task brief treated the car fee as unconfirmed, but PRD §6.4 and ADR-016
already record the project owner's 2026-12-14 confirmation of 1,200,000 VND/vehicle/month. The code
holds no amount; the leader should re-verify the figure before staff enter the first car rate.

Verification (2026-12-14, JDK 21 local runtime with Java 17 target, PostgreSQL 18 in Docker, Node 24):

- `python -m unittest discover -s contracts/tests`: 76 tests pass.
- `bash scripts/backend.sh verify` against an isolated `bluemoon_test` database with
  `APP_FEE_DEFAULT_RATES_ENABLED=false`: 290 unit/web tests and 159 integration tests pass (1 skipped:
  `BootstrapIT` skips when accounts already exist).
- Frontend: `npm run typecheck`, `lint`, `format:check`, `test` (316 tests in 61 files), `build`
  all pass.
- Not run: browser/end-to-end checks against a running stack (no E2E suite exists in the repository).
