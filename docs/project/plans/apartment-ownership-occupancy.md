# Lane B — Ownership, Occupancy, And Apartment UI

Implemented on 2026-12-11 against the B1 contract, ADR-007, and the existing V2 schema.

## Delivered Behavior

- `POST /api/v1/apartments/{id}/owner-transfer` closes the open ownership period and inserts its replacement in one transaction. The SQL statements execute in that order and both roll back if insertion fails. The boundaries meet at the supplied effective date.
- The new owner is validated through `PersonService.lockEligibleApartmentOwner`. The person lock is held through commit. Email and CCCD remain mandatory while unfinished ownership exists, including when the profile is edited.
- Apartment mutations use a shared pessimistic row lock. Retired apartments reject transfer and occupancy assignment with `409`. PostgreSQL `WITHOUT OVERLAPS` constraints remain the final guard for competing apartment, owner, and household periods.
- Ownership history returns retained periods ordered by start date descending and id ascending.
- Occupancy assignment requires a household and a start date. `OWNER_OCCUPIED` checks ownership and household membership at that date. A later transfer preserves the recorded occupancy classification.
- Ending occupancy updates its exclusive end date. Historical rows are retained. The temporal foreign key protects dependent temporary-residence coverage, including cancelled records.
- Current owner, household, and occupancy status are derived on the building date in `Asia/Ho_Chi_Minh`. Occupancy ending today is already outside its period. Future end dates preserve occupancy until that date.
- Owner and household list filters use those same current-period rules. List results and relationship summaries share a repeatable-read snapshot.
- The frontend includes an apartment detail route, ownership history, a searchable owner selector, transfer and occupancy dialogs, three occupancy-state chips, and owner/household filters.

## Integration With Lane C

C1, the C2 contract and the C3 household APIs are merged (update 2026-12-14); the cross-lane flow is covered by `CrossLaneFlowIT`.

B3 uses D2's documented public reference-service boundary over the approved V2 household tables. `HouseholdReferenceService.lockHouseholdForOccupancy(UUID)` returns an empty optional for a missing household and otherwise returns its open state while holding a row lock. Existing D2 callers retain their original methods.

Transfer locks the prospective owner before the apartment. Occupancy start/end locks the household before the apartment. An owner-occupied assignment then share-locks the membership covering its start date. C3 must retain compatible lock ordering and serialize household closure and membership changes with these operations. The integration tests create isolated household and membership fixtures. Verification through C3's real creation, transfer, and closure APIs remains pending.

The occupancy dialog accepts the existing household UUID until the C3 APIs are implemented. Owner lookup uses the public people API.

## Initial Ownership And Authentication

The project owner explicitly chose to retain B1's compatibility behavior on 2026-12-11. Apartment creation keeps its existing payload. Transfer operates on a previously imported open ownership period and returns `409` when that period does not exist. The UI offers transfer when ownership history contains an open period. Initial-owner entry and the invariant-3 create rollout remain deferred.

The existing temporary apartment access policy applies until A6. Authenticated actor audit fields follow the later A6 integration.

## Verification

Run the backend checks with a separate PostgreSQL 18 test database and the documented datasource settings.

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress verify
```

Run the command from `backend/`. `ApartmentRelationshipsIT` covers adjacent transfers, failed-insert rollback, competing transfers and assignments, retired conflicts, owner eligibility, membership at the requested date, dependent-record coverage, retained history, derived fields, filters, and malformed input.

From `frontend/`, run `npm run lint`, `npm run format:check`, `npm run typecheck`, `npm run test`, and `npm run build`. Frontend flow tests cover detail loading, ownership history, transfer, occupancy assignment and ending, and filter serialization.

Verification on 2026-12-11 passed 59 backend unit/web tests and 82 integration tests, including 21 Lane B relationship cases, against an isolated PostgreSQL 18.6 database. The local host used JDK 23 with Java 17 compilation target. The frontend passed all 104 tests, lint, formatting, typecheck, and production build on Node 24.22.3. All 16 existing contract tests passed on Python 3.12 with UTF-8 mode, and `git diff --check` passed. CI on JDK 17 and full C3 workflow integration remain pending.
