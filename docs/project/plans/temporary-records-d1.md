# D1 — Temporary Records Contract And Authority Export Proposal

## Status And Ownership

- Follow-up 2026-11-20: [D2 backend and integration handoff](temporary-records-d2.md) implements this contract ahead of C3/B3 using narrow reference services. The current OpenAPI security declarations now reflect temporary public development access until A6; the D1 notes below preserve the original target design.
- Prepared: 2026-11-19; contract draft ready for cross-lane review, not implemented.
- Owner: Nguyễn Huy Hoàng (D + E4).
- Suggested reviewer: Hùng Lâm (B); wave 1 coordinator: Khánh Phùng (C).
- Requirements: US-POP-002/003, FR-RES-005/006/007, FR-AUTH-014, ADR-007/009.
- Sources: [PRD](../../product/prd.md), [OpenAPI](../../../contracts/openapi.yaml), [database schema](../../architecture/database_schema.md), [team plan](../team_plan.md).
- Export decision: **pending project leader**. This proposal is not an accepted ADR and does not resolve PRD open question 4.

## Contract Scope

| Method | Path | Operation |
| --- | --- | --- |
| GET | `/api/v1/temporary-absences` | `listTemporaryAbsences` |
| POST | `/api/v1/temporary-absences` | `registerTemporaryAbsence` |
| POST | `/api/v1/temporary-absences/{id}/end` | `endTemporaryAbsence` |
| POST | `/api/v1/temporary-absences/{id}/cancel` | `cancelTemporaryAbsence` |
| GET | `/api/v1/temporary-residences` | `listTemporaryResidences` |
| POST | `/api/v1/temporary-residences` | `registerTemporaryResidence` |
| POST | `/api/v1/temporary-residences/{id}/end` | `endTemporaryResidence` |
| POST | `/api/v1/temporary-residences/{id}/cancel` | `cancelTemporaryResidence` |

Both `ACCOUNT_ADMIN` and `STAFF` can use these operations under FR-AUTH-014. OpenAPI declares the target JWT bearer security explicitly. D1 does not change `SecurityConfig` or expose running endpoints. Any temporary development access during D2 must follow the team plan and be removed by A6.

Registration takes person/household IDs, `startDate`, `expectedEndDate`, `reason`, and either `destination` (absence) or `apartmentId` plus `previousLocation` (residence). Text must contain a non-whitespace character. The server owns IDs, lifecycle, and audit timestamps. Request schemas reject lifecycle/audit fields supplied by the client. A successful registration returns `201` and the record; end/cancel return `200` and the updated record. No hard delete or generic update is introduced.

End takes `actualEndDate`; cancel needs no body and records server time in `cancelledAt`. Only `REGISTERED` can become `ENDED` or `CANCELLED`. Both terminal states reject repeated end/cancel with `409`. An ended record requires `actualEndDate` and omits `cancelledAt`; a cancelled record requires `cancelledAt` and omits `actualEndDate`. Missing lifecycle fields are omitted rather than serialized as null. Passing the expected end date does not automatically change status.

### Temporal And List Semantics

- Dates are business calendar dates in `Asia/Ho_Chi_Minh`. Periods are `[startDate, actualEndDate ?? expectedEndDate)`; each end must be strictly after start.
- An absence requires current household membership at registration, plus membership coverage of its entire effective period. Residence requires occupancy coverage for the exact receiving household/apartment pair and never inserts membership.
- End may shorten or extend the expected period; D2 must recheck coverage and same-type per-person overlap atomically. Adjacent periods are valid. The existing schema does not forbid an absence overlapping a residence; D1 adds no cross-type exclusion.
- Cancellation excludes the row from overlap checks but retains the temporal FK and historical dates. B/C must preserve coverage even for cancelled rows. Ending membership/occupancy cannot invalidate those references.
- Lists combine `personId`, `householdId`, `status`, `dateFrom`, and `dateTo` with AND. Omitted status includes all three statuses, including cancelled history.
- Date filters select overlap, not containment or start-date-only matches: `startDate < dateTo AND effectiveEnd > dateFrom`, omitting the comparison for each absent bound. Both supplied bounds require `dateFrom < dateTo`; otherwise `422`.
- For example, a record `[2026-11-10, 2026-11-20)` matches `[2026-11-19, 2026-11-21)` but not `[2026-11-20, 2026-11-21)`. If ended on November 15, it no longer matches the first query.
- Reuse `Page`, `Size`, `Sort`, and flat `PageMetadata`: `{ items, page, size, totalElements, totalPages }`. Default sort is `startDate,desc`; allowed fields are `startDate`, `expectedEndDate`, `createdAt`, with `id,asc` as the tie-breaker. No matches or unknown filter IDs return an empty collection; a page beyond the last retains actual totals.

### Error Mapping

| HTTP | Meaning / code |
| --- | --- |
| 400 | Parsing/type failure: `MALFORMED_REQUEST` |
| 401 / 403 | Missing/invalid authentication or insufficient role |
| 404 | Mutation references a missing record/person/household/apartment: `RESOURCE_NOT_FOUND` |
| 409 | Invalid lifecycle transition: `TEMPORARY_RECORD_STATE_CONFLICT`; same-type per-person overlap: `TEMPORARY_RECORD_OVERLAP` |
| 422 | Invalid fields, dates, filter values, sorting, pagination, or insufficient membership/occupancy coverage: `VALIDATION_FAILED` |

All errors use the existing `Error` and `ErrorDetail` shapes. D2 must translate coverage violations intentionally instead of exposing SQL errors or relying only on the generic integrity-to-409 handler. Database constraints remain the final concurrent-write guard.

## FR-RES-007 Decision Packet For The Project Leader

FR-RES-007 currently requires retrieval for provision to competent authorities. It does not yet require a downloadable file, a government submission integration, or a particular form. D1 supplies list/filter contracts for temporary records; it does not claim to complete all resident/population retrieval in lanes B/C.

| Option | Benefit | Limitation |
| --- | --- | --- |
| A — Retrieval only for v1 | Smallest scope; use reviewed search/list screens | No downloadable handoff file |
| B — CSV download | Simple tabular interchange; easy to inspect and test | No official page layout; spreadsheet escaping and encoding must be specified |
| C — XLSX download | Typed cells and multiple sheets | More implementation/library work; template still needs approval |
| D — PDF/official form | Fixed printable layout | Requires an approved authority template and field mapping |

**Recommendation for discussion:** choose B only if a downloadable handoff is required and the recipient accepts CSV; otherwise choose A for v1. Do not implement C/D without a concrete recipient template. No format is approved by this document.

Proposed CSV profile, subject to approval:

- Separate absence/residence datasets, UTF-8 with BOM, comma delimiter, header row, CRLF, double-quote escaping, and spreadsheet formula-injection protection for user-entered text.
- Candidate columns: record ID, record type, person ID/full name, household ID, apartment ID/code for residence, start date, expected end, actual end, lifecycle, destination/previous location, reason, cancellation time. Leader must confirm whether location/reason are necessary; CCCD, email, and phone are excluded from this proposal unless explicitly required.
- Use the reviewed list filters and ordering, including effective-period overlap. Decide whether names/codes are current labels or historical snapshots; current tables alone do not provide historical name snapshots.
- Decide whether to export all matching rows or a bounded selection, the maximum size and behavior when exceeded, and whether cancelled history is included by default. Never silently export only the current UI page or silently truncate.
- Confirm who downloads (proposal: the existing `ACCOUNT_ADMIN`/`STAFF` population roles), the recipient, purpose, and whether download auditing/retention is needed. Those fields and workflows may require separate contract/schema work.

The leader's decision should record: selected option, covered datasets (temporary records only or broader population), mandatory fields/template, role access, filter/status defaults, row limit, label/snapshot policy, and any audit requirement. Then record an accepted ADR, update PRD question 4/FR-RES-007, and review a separate export contract before implementation. D2/D3 for existing temporary-record behavior can proceed independently of export approval once their dependencies are available.

## Review And Validation

The branch starts from `origin/main` at `a9bb8b7`. Reviewed teammate history includes `2403cd2` (member assignments), `3eb72c4` (person slice plan), `a9bb8b7` (auth policy), and B1 `fe3c7c1` (ownership/occupancy contract). B1 changes `contracts/openapi.yaml` and `docs/project/tasks.md`; D1 preserves its apartment operations/components and adds distinct temporary-record names. Shared pagination/error/security schemas are reused without changing them.

Verified 2026-11-19: all nine contract tests and `git diff --check` pass. A three-way merge simulation against B1 `fe3c7c1` is clean for both shared files; the simulated contract passes the same nine tests and retains every B1 operation/component. The original main operations/components are also unchanged. This is a compatibility check at those commits, not a merge into either branch; repeat it if teammates update their branches.

Run contract checks from the repository root:

```sh
python3 -m venv /tmp/bluemoon-contract-tests
/tmp/bluemoon-contract-tests/bin/pip install -r contracts/requirements-test.txt
/tmp/bluemoon-contract-tests/bin/python -m unittest discover -s contracts/tests -v
git diff --check
```

The checks validate the complete OpenAPI 3.1 document and references, examples, request constraints, lifecycle response combinations, and flat list payloads. They do not test database comparisons, SQL transactions, authorization execution, or live endpoints.

D2 integration acceptance must additionally cover membership/occupancy coverage (including cancelled rows), adjacent/overlapping periods, concurrent registration and end/cancel, shortening/extending the actual end, half-open filter boundaries, AND filters, stable pagination, and both allowed/denied roles after A6. D2 waits for C3 and B3; D3 adds registration dialogs and confirmed end/cancel flows. Export follows only after the leader's recorded decision.
