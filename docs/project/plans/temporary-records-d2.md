# D2 — Temporary Absence And Residence Backend

## Delivery Status

Prepared 2026-11-20 by Nguyễn Huy Hoàng. Suggested reviewers: Hùng Lâm (B) for apartment/occupancy integration and Khánh Phùng (C) for person/household integration. Requirements: US-POP-002/003, FR-RES-005/006; contract: [OpenAPI](../../../contracts/openapi.yaml); schema: unchanged V2 and [database model](../../architecture/database_schema.md).

Branch `codex/lane-d2-temporary-records` is based on D1 `8e3a223`, not a merge of B1 or other feature branches. At preparation time `origin/main` is `a9bb8b7` and B1 is `fe3c7c1`; C3/B3 are absent from the remote, confirmed by the task owner. The D2 request proceeds ahead of the original delivery wave with narrow reference reads against the existing approved V2 tables. This does not complete C3/B3 or approve their public API contracts. D1 must be integrated before D2; no merge is performed by this task.

## Implemented Behavior

- Eight D1 operations: register/list/end/cancel for absence and residence, in `vn.bluemoon.temporaryrecord`.
- Validate required fields and nonblank text, exact ISO date strings, unknown request properties, UUID parsing, date ordering, pagination and a sort allowlist. Unknown request fields return `422`; malformed JSON, types or dates return `400`. Jackson changes are scoped to D2 request DTOs.
- Registration creates `REGISTERED` records with database-generated UUIDv7/audit instants. Absence requires current membership on the building date (`Asia/Ho_Chi_Minh`). Residence references an existing person, household and apartment and never creates membership.
- PostgreSQL's generated `effective_period` and temporal FKs enforce full membership/occupancy coverage, including coverage across adjacent parent periods. V2's per-person exclusion constraints prevent same-type non-cancelled overlap; touching endpoints are allowed. No additional cross-type exclusion is introduced.
- End/cancel select the target row `FOR UPDATE` inside a transaction. Only `REGISTERED` may transition. End preserves expected dates and rechecks coverage/non-overlap through the generated range and constraints; cancel sets its UTC instant and retains the historical FK. Concurrent end/cancel must have one success and one state conflict.
- Lists use AND filters, effective-period overlap with half-open bounds, all statuses by default, flat pagination, and a unique `id ASC` tie-breaker. Count/items share a repeatable-read snapshot. Large page offsets use `long`, avoiding integer overflow.
- Domain errors use the existing safe envelope and request IDs: missing references/records `404`, overlap/state conflict `409`, semantic/coverage failure `422`. A scoped advice avoids editing other lanes' handlers. Database exception text is never returned.

No schema change, migration, dependency, frontend, export implementation, or person/household/occupancy write API is included. Persistence uses existing Spring JDBC facilities for the two temporary-record tables, keeping PostgreSQL-generated ranges/IDs authoritative rather than duplicating them in a JPA model. Application transaction management is unchanged.

## Reference Service Contract For B/C Review

These narrow helpers are implemented in the **owning module**, backed by that module's reference repository. D2 imports only the public service classes, never another feature's repository/entity. They exist to make D2 testable while the full C3/B3 workflows are unavailable. B/C review of these interfaces remains pending; adapt callers together if the owners consolidate these methods into their future services.

| Service method | Owner | Behavior |
| --- | --- | --- |
| `PersonReferenceService.lockExistingPerson(UUID)` | C | Returns existence and holds a person key-share lock |
| `HouseholdReferenceService.lockExistingHousehold(UUID)` | C | Returns existence and holds a household key-share lock |
| `HouseholdReferenceService.lockCurrentMembership(householdId, personId, LocalDate)` | C | Returns whether membership covers the supplied business date; share-locks the matching membership row |
| `ApartmentReferenceService.lockExistingApartment(UUID)` | B | Returns existence and holds an apartment key-share lock |

All helpers require an existing transaction (`MANDATORY`); locks survive until its completion. D2 registration takes locks in person → household → current membership/apartment order. These methods do not create, archive, transfer or rewrite upstream data, and do not treat owner status as membership. They check existence rather than inventing archive/retirement eligibility rules absent from D1. Full temporal coverage is enforced by the existing FK rather than a race-prone application-only existence query.

With referenced parent keys locked, D2 writes map SQLSTATE `23503` to coverage `422`, `23P01` to overlap `409`, and `23514` to semantic `422`. End/cancel retain the same parent references. Exceptions abort the transaction; no success response is sent after a rejected write.

B3/C3 must preserve dependent temporary-record coverage when closing occupancy/membership, including cancelled records. The database already enforces this; their HTTP services must translate the failure according to their own contracts. Recheck lock order and full upstream/downstream flows after their real services arrive. SQL fixtures in D2 tests are not a replacement for those workflows.

## Security And Audit Handoff To A6

Per the team plan's temporary lane access rule, D2 routes have a commented `permitAll` entry until A6. OpenAPI explicitly declares `security: []` for current runtime behavior and records the future bearer requirement in `x-target-security`. The documented `401`/`403` responses are marked as target behavior after A6. JWT issuance/verification and real role enforcement are not implemented by D2; do not describe these development endpoints as protected.

Existing nullable `created_by`/`updated_by` columns remain null while no authenticated actor exists. Database timestamps and cancellation time are recorded. A6 must wire the authenticated account identity to audit writes and restrict both routes to `ACCOUNT_ADMIN`/`STAFF`, with allowed/denied role tests. No fake account or default administrator is seeded.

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

Verification on 2026-11-20: 48 unit/web tests pass locally on Java 17, including 18 D2 cases; all nine OpenAPI/payload tests pass. The [initial CI run](https://github.com/sieucapprovjp/Project_CNPM/actions/runs/44631176515) passes repository validation, backend build and PostgreSQL 18 integration (54 cases, including 27 D2 cases), and all frontend checks. Subsequent request-validation refinements are also covered by the branch's CI before handoff. `git diff --check` passes. A merge simulation with B1 `fe3c7c1` is clean; neither B1 nor main is merged or changed.

Local Docker is installed but its daemon is unavailable and starting it requires host administrator access. PostgreSQL integration verification therefore uses the existing isolated CI service, not a local database. The tests do not use or seed production data.

Still pending: B/C interface review; end-to-end integration through actual C3/B3 creation/transfer/closure APIs; A6 JWT guards and actor audit; D3 frontend; leader decision and separate export contract. D2 backend tests alone do not complete these milestones.
