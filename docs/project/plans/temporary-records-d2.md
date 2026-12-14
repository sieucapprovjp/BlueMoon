# D2 — Temporary Absence And Residence Backend

## Delivery Status

Prepared 2026-11-20 by Nguyễn Huy Hoàng. Suggested reviewers: Hùng Lâm (B) for apartment/occupancy integration and Khánh Phùng (C) for person/household integration. Requirements: US-POP-002/003, FR-RES-005/006; contract: [OpenAPI](../../../contracts/openapi.yaml); schema: unchanged V2 and [database model](../../architecture/database_schema.md).

Branch `feature/d2-temporary-records-completion` is based on `origin/main` `22e600f`, which already contains the merged D1 contract and the person and apartment slices. The implementation was ported selectively from the earlier `codex/lane-d2-temporary-records` branch (`a9f0be3`), which is kept untouched as a reference; shared files (`SecurityConfig`, `openapi.yaml`, tests, docs) were applied on top of main rather than replacing it. C3/B3 are still absent from main; D2 proceeds with narrow reference reads against the existing approved V2 tables. This does not complete C3/B3 or approve their public API contracts.

## Implemented Behavior

- Ten operations: register/list/end/cancel for absence and residence plus the later `PATCH` edit (see "Edit" below), in `vn.bluemoon.temporaryrecord`.
- Validate required fields and nonblank text, exact ISO date strings, unknown request properties, UUID parsing, date ordering, pagination and a sort allowlist. Unknown request fields return `422`; malformed JSON, types or dates return `400`. Jackson changes are scoped to D2 request DTOs.
- Registration creates `REGISTERED` records with database-generated UUIDv7/audit instants. Absence requires current membership on the building date (`Asia/Ho_Chi_Minh`). Residence references an existing person, household and apartment and never creates membership.
- PostgreSQL's generated `effective_period` and temporal FKs enforce full membership/occupancy coverage, including coverage across adjacent parent periods. V2's per-person exclusion constraints prevent same-type non-cancelled overlap; touching endpoints are allowed. No additional cross-type exclusion is introduced.
- End/cancel select the target row `FOR UPDATE` inside a transaction. Only `REGISTERED` may transition. End preserves expected dates and rechecks coverage/non-overlap through the generated range and constraints; cancel sets its UTC instant and retains the historical FK. Concurrent end/cancel must have one success and one state conflict.
- Lists use AND filters, effective-period overlap with half-open bounds, all statuses by default, flat pagination, and a unique `id ASC` tie-breaker. Count/items share a repeatable-read snapshot. Large page offsets use `long`, avoiding integer overflow.
- Domain errors use the existing safe envelope and request IDs: missing references/records `404`, overlap/state conflict `409`, semantic/coverage failure `422`. A scoped advice avoids editing other lanes' handlers. Database exception text is never returned.

No schema change, migration, dependency, frontend, export implementation, or person/household/occupancy write API is included. Persistence uses existing Spring JDBC facilities for the two temporary-record tables, keeping PostgreSQL-generated ranges/IDs authoritative rather than duplicating them in a JPA model. Application transaction management is unchanged.

## Reference Service Contract For B/C Review

These narrow helpers live in D's own package `vn.bluemoon.temporaryrecord.reference` as an explicit integration boundary, so D2 neither edits the person/apartment packages nor creates a `household` package that C3 will own. They use plain SQL against the approved V2 tables and import no other feature's entity or repository. They exist to make D2 testable while the full C3/B3 workflows are unavailable. B/C review of these interfaces remains pending; replace these classes with the owners' services (callers change only their imports) when the owners consolidate these methods into their future services.

| Service method | Owner | Behavior |
| --- | --- | --- |
| `PersonReferenceService.lockExistingPerson(UUID)` | C | Returns existence and holds a person key-share lock |
| `HouseholdReferenceService.lockExistingHousehold(UUID)` | C | Returns existence and holds a household key-share lock |
| `HouseholdReferenceService.lockCurrentMembership(householdId, personId, LocalDate)` | C | Returns whether membership covers the supplied business date; share-locks the matching membership row |
| `ApartmentReferenceService.lockExistingApartment(UUID)` | B | Returns existence and holds an apartment key-share lock |

All helpers require an existing transaction (`MANDATORY`); locks survive until its completion. D2 registration takes locks in person → household → current membership/apartment order. These methods do not create, archive, transfer or rewrite upstream data, and do not treat owner status as membership. They check existence rather than inventing archive/retirement eligibility rules absent from D1. Full temporal coverage is enforced by the existing FK rather than a race-prone application-only existence query.

With referenced parent keys locked, D2 writes map SQLSTATE `23503` to coverage `422`, `23P01` to overlap `409`, and `23514` to semantic `422`. End/cancel retain the same parent references. Exceptions abort the transaction; no success response is sent after a rejected write.

B3/C3 must preserve dependent temporary-record coverage when closing occupancy/membership, including cancelled records. The database already enforces this; their HTTP services must translate the failure according to their own contracts. Recheck lock order and full upstream/downstream flows after their real services arrive. SQL fixtures in D2 tests are not a replacement for those workflows.

## Security And Audit (A6, implemented 2026-12-12)

Both routes now require a bearer token for `ACCOUNT_ADMIN` or `STAFF`, the OpenAPI operations declare `bearerAuth`, and register, end and cancel write the authenticated account to `created_by`/`updated_by` through `CurrentActor`. Integration tests authenticate with `StaffBearerTestConfig`. No fake account or default administrator is seeded. Handled in the [household and A6 handoff](household-c3-a6.md).

## Verification And Remaining Work

From the repository root:

```sh
bash scripts/backend.sh test
# With a separate PostgreSQL 18 test database and the documented datasource settings:
bash scripts/backend.sh verify
# With the D1 Python test environment:
python -m unittest discover -s contracts/tests -v
git diff --check
```

`TemporaryRecordWebTest` covers request binding, missing/blank/unknown fields, date syntax, query validation, and errors. Service tests cover the building-date/UTC boundary and rejecting non-current membership before a write. `TemporaryRecordIT` exercises real HTTP/database registration, end/cancel, temporal coverage failures, rollback, per-person overlap and adjacency, date filters, stable pagination, missing references, unchanged membership, and concurrent writes. Test fixtures use isolated generated IDs and are removed after each case.

Verification on 2026-12-04 on the rebased branch (base `22e600f`): 56 backend unit/web tests pass locally on Java 17 (including the main-branch apartment/person tests and 18 D2 cases), all nine OpenAPI/payload contract tests pass, and `git diff --check` is clean. `TemporaryRecordIT` requires PostgreSQL 18, which is unavailable locally (no Docker daemon); it is verified only by the repository's CI service on the pushed branch. The earlier branch's CI runs do not count for this branch. The tests do not use or seed production data.

**Update 2026-12-14:** every item below was completed later (C3/B3 flow in `CrossLaneFlowIT`, A6 guards and actor audit in PRs #18 and #26, CSV export in PR #27 per ADR-013) and the review is closed by ADR-015. Original note: B/C interface review; end-to-end integration through actual C3/B3 creation/transfer/closure APIs; A6 JWT guards and actor audit; leader decision and separate export contract. D2 backend tests alone do not complete these milestones.

## D3 Frontend

Implemented in `frontend/src/features/temporary-record` (API boundary, TanStack Query hooks, filter/validation helpers, HeroUI components, Vietnamese copy) with routes `/temporary-absences`, `/temporary-absences/new`, `/temporary-residences`, `/temporary-residences/new` and shell navigation links "Tạm vắng" and "Tạm trú". It calls the D1/D2 operations, including the edit `PATCH`.

- **List:** one page component per kind with status, person, household and date-range filters, flat pagination (`page`, `size`, `totalElements`, `totalPages`), and loading, empty, filtered-empty and error-with-retry states. Person names and apartment codes are resolved through the person and apartment modules' `getPerson`/`getApartment`; unresolved ids fall back to the raw id.
- **Register:** cư dân is picked through the people list API (active people, name search) and the apartment through the apartment list API (active apartments, code search). Client validation mirrors the request schemas (required fields, UUID, non-blank text, `expectedEndDate` after `startDate`); backend `422`/`409`/`404` responses map to field errors or a form alert, including the overlap and state-conflict codes.
- **Detail:** a dialog over the list item. The contract defines no detail operation, so no extra request is made.
- **End / cancel:** only for `REGISTERED` rows. End asks for `actualEndDate` (after `startDate`); cancel uses a confirmation dialog. Both invalidate the kind's list queries.
- **Edit:** a "Sửa" button on `REGISTERED` rows opens a dialog pre-filled from the list item (there is still no detail operation), sends only the changed fields, and refuses an unchanged save. See "Edit" below.
- **Household input:** the household is chosen with `HouseholdPicker`, backed by the C3 household list API (active households when registering, all when filtering). The detail dialog still shows the household id.
- **Security:** the screens sit behind `RequireAuth` (A6); see `docs/architecture/frontend.md`. Both backend roles may use them, so no role-based hiding is needed.

Frontend verification (Node 24): `npm run lint`, `format:check`, `typecheck`, `build` and `test` pass; 36 new Vitest cases cover the API boundary, filters, validation, list page, register form, detail, end and cancel dialogs, and routing. On 2026-12-10, with a throwaway PostgreSQL 18.7, `bash scripts/backend.sh verify` passed (59 unit/web and 61 integration tests, including 27 `TemporaryRecordIT` cases), and curl against the running backend confirmed the flat list payload, CORS for the frontend origin, and the `422`/`400`/`404` error envelopes. The browser UI has not been driven against a running backend; component behavior is covered by the Vitest suite only.

## Edit (`PATCH /api/v1/temporary-absences/{id}`, `/temporary-residences/{id}`)

Added on request so a registration can be corrected without cancelling it (2026-12-13).

- **Contract:** `updateTemporaryAbsence` and `updateTemporaryResidence` take `TemporaryAbsenceUpdateRequest` / `TemporaryResidenceUpdateRequest` (partial, `minProperties: 1`, `additionalProperties: false`). Editable: `startDate`, `expectedEndDate`, `destination` or `previousLocation`, `reason`. The person, household, apartment and lifecycle fields are rejected with `422`; to change them, cancel and register again. This keeps the registered-person and coverage rules in one place.
- **Rules:** only `REGISTERED` records (otherwise `409 TEMPORARY_RECORD_STATE_CONFLICT`); an empty body is `422`; an explicit `null` or a non-string is `400`; the merged `expectedEndDate` must be after `startDate`. Coverage and overlap are not re-implemented: the write goes through the same `V2` range, temporal foreign key and exclusion constraint as registration and `end`, so failures surface as `422` (gap) or `409 TEMPORARY_RECORD_OVERLAP`, and the row is unchanged. The record is locked `FOR UPDATE` first, so it serialises with `end`/`cancel`.
- **Audit:** `updated_at` and `updated_by` (from `CurrentActor`) change; `created_*` do not.
- **Not rechecked:** unlike registration, an absence edit does not require the person to be a member *today*; the full-period coverage constraint is the rule, because the person may legitimately have joined the household after the start date was first registered.
- **Verification (2026-12-13):** contract tests, backend unit/web tests and 33 `TemporaryRecordIT` cases on PostgreSQL 18.7 (six new edit cases), and the frontend suite pass. The browser UI was not driven against a running backend.
