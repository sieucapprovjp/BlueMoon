# Household (C3/C4) And Auth Guards (A6) Handoff

Branch `feature/a6-auth-guards-c3-households`, based on `main` `7ef8644`. Status: implemented, awaiting review. Nothing here is merged.

This work was done on behalf of other lanes so D2 could be completed end to end. Each owner should review their part:

- **Lane A (Việt Hưng):** the A4 operations A6 needs, JWT, route guards, actor audit, and the frontend login and activation screens (A5).
- **Lane C (Khánh Phùng):** the C3 household backend and the C4 household screens, built to the C2 contract as written.

## A6: What Was Implemented

- Operations (A2 contract): `POST /api/v1/auth` (login), `POST /api/v1/auth/refresh`, `POST /api/v1/auth/logout`, `GET /api/v1/me`, `POST /api/v1/accounts/{accountId}/activate`.
- `SecurityConfig`: public auth and activation POSTs; `hasAnyRole(ACCOUNT_ADMIN, STAFF)` on apartments, people, households, temporary records, fee rates, campaigns, billing cycles and mandatory charges; everything else denied.
- Tokens, refresh rotation and reuse detection follow ADR-012; see [`api.md`](../../architecture/api.md) and [`backend.md`](../../architecture/backend.md). Set `APP_AUTH_JWT_SECRET` (at least 32 bytes) in any shared environment; otherwise each process invents its own key and tokens do not survive a restart.
- Actor audit: temporary-record register, end and cancel write `created_by`/`updated_by`. The E1/E2 actor columns (`V4`/`V5`) are **not** wired yet.
- Contract: 36 operations moved from `security: []` plus `x-target-security` to `bearerAuth`; contract tests assert it.
- Frontend: `features/auth` (login, activation, token store, interceptors, `RequireAuth`) and a signed-in account with sign-out in the shell. Storage decision is in [`frontend.md`](../../architecture/frontend.md).

### Remaining Lane A Work (separate branches)

SMTP delivery and the remaining lane A operations were done in follow-up branches (`feature/a-smtp-activation-email`, `feature/a-account-lifecycle`, stacked in that order). They add: staff issuing, replacement link, disable/restore, profile, password change, password reset (migration `V6`), the `activationEmailSent` field, and the activation link `/activate?accountId=<uuid>&token=<token>`.

Known limit that stays open: the E1/E2 actor columns (`V4`/`V5`) are not yet written with the authenticated account. The A4 follow-up now validates the account and refresh-session family for each bearer request, so disabled accounts and revoked sessions lose access immediately.

## C3/C4: What Was Implemented

Nine operations under `/api/v1/households`: list, create, detail, member list, add member, end member, head history, head transfer, close. Backend uses JDBC over the V2 tables and relies on the PostgreSQL temporal constraints; SQLSTATE `23P01`/`23505` map to overlap `409` and `23503` to `TEMPORARY_RECORD_COVERAGE_CONFLICT` `409`. Business dates use `Asia/Ho_Chi_Minh`.

Frontend `features/household`: list with search and status filter, create (head plus optional members), detail with members, head history, add member, end member, change head and close dialogs. Temporary-record registration and filters now use `HouseholdPicker` instead of a UUID box.

## Open Points

1. **Contract inconsistency:** for `addHouseholdMember` with `endPriorMembership`, the description says `409` when the prior membership starts on or after the new start date, but the response catalog says `422`. The implementation returns `422`. The contract owner should pick one.
2. **Integration tests:** on 2026-12-13 `bash scripts/backend.sh verify` ran against a throwaway PostgreSQL 18.7 and passed: 163 unit/web tests and 102 integration tests (1 skipped, `BootstrapIT`), including `HouseholdIT`. CI should repeat this.
3. **Not exercised in a browser:** frontend behavior is covered by Vitest only.
4. **Export (FR-RES-007)** and **editing temporary records** were deliberately not built: export awaits the leader's decision and the contract has no update operation.
