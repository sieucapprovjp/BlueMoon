# First Owner, Authority Exports And Operating Rates

Implemented 2026-12-13 after the project leader asked the delivery team to decide the open
items from the final review. Requirements: FR-RES-007, FR-FEE-003, FR-AUTH-014; decisions:
[ADR-013](../../architecture/decisions.md) (exports) and ADR-014 (rates).

## What changed

| Gap | Fix |
| --- | --- |
| A new apartment had no way to receive its first owner, so billing was blocked with `APARTMENT_WITHOUT_OWNER` | `POST /api/v1/apartments/{id}/initial-owner` (`assignInitialApartmentOwner`): only for an apartment with no ownership history, start date not in the future, owner needs email and CCCD, the temporal keys reject an owner who already owns another apartment over the period. The apartment detail page offers it in place of the transfer button, and a newly created apartment opens its detail page. |
| FR-RES-007 export format undecided | Three CSV downloads, see ADR-013. Frontend export buttons on the household list and both temporary-record lists. |
| No real fee rates | Service 5,000 and management 7,000 VND/m²/month from 2027-01-01, entered by `OperatingRateInitializer` when `APP_FEE_DEFAULT_RATES_ENABLED=true`, see ADR-014. |
| Contract still declared `security: []` on 16 protected apartment and person operations | They now declare `bearerAuth`; a contract test fails if any other operation is unauthenticated. |
| `person`, `apartment`, `apartment_ownership` and `household_occupancy` audit columns were never written | Written from the signed-in account (`created_by`, `updated_by`). |
| Outdated notes that actor columns wait for A6, and migrations `V1`–`V4` | `database_schema.md` and `backend.md` corrected; the next migration number is `V7`. |

## Decisions the leader may still change

- **Rates** are working figures, not market data. Set `APP_FEE_SERVICE_RATE`,
  `APP_FEE_MANAGEMENT_RATE` and `APP_FEE_RATES_EFFECTIVE_FROM` before the first start, or close and
  replace the rates in the application afterwards.
- **Export** includes CCCD and phone number because declarations to authorities identify the person.
  The files are personal data once downloaded.

## Known limits kept on purpose

- Logging out revokes the refresh session, but an access token already issued stays valid until it
  expires (at most 30 minutes, ADR-012). Disabled accounts are rejected immediately.
- No export audit table; each export writes a log line with the dataset, row count and account.
- The ownership history shows the owner's id, not a name.

## Verification (PostgreSQL 18.7)

- Contract tests: 47 passed.
- Backend: `ApartmentInitialOwnerIT`, `AuthorityExportIT`, `CsvWriterTest`, `OperatingRateInitializerTest`
  and the full suite.
- Frontend: lint, typecheck and Vitest, including the first-owner dialog and `ExportButton`.
