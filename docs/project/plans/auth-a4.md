# A4 Handoff: Backend Authentication Core

Owner: Việt Hưng
Suggested reviewer: Huy Trần
Status: Implementation ready for review, 2026-12-13

## Scope

Implements Lane A4 against FR-AUTH-004 through FR-AUTH-015 and ADR-005, ADR-009, ADR-012:

- Administrator-only staff issue/list/disable/restore and replacement activation routes. Disable/restore retain actor, timestamp, and reason; disabling revokes sessions.
- Activation and reset links are random, stored as SHA-256 hashes, single-use, and expire after 24 hours. Replacements invalidate unresolved prior links.
- SMTP activation/reset adapters use backend configuration and never log raw links, passwords, or credentials. Issue and replacement responses expose SMTP acceptance through `X-Activation-Email-Sent`; accounts remain pending after a failed send.
- Login issues 30-minute JWT access tokens and 30-day sliding refresh sessions. Refresh tokens are hashed, rotated on use, and token-family reuse revokes the family. Access requests also check persisted session state.
- Profile updates are limited to full name and phone. Password changes require the current password and retain only the current refresh session; password resets revoke every refresh session. Reset requests use identical responses for known and unknown emails and are throttled per email in-process.
- Account-management routes require `ACCOUNT_ADMIN`; `/me`, logout, and password change require authentication. A6 also protects apartment, person, household, temporary-record, and fee routes for `ACCOUNT_ADMIN` or `STAFF`.

No schema migration was needed; the existing V1–V3 account/session tables support the slice.

## Verification

- `mvnw.cmd test` with the Mockito jar supplied as a Java agent: **146 tests passed, 0 failures/errors** (unit and web suite; includes A4 unit tests, A6 role-guard tests, actor resolution tests, and auth-link contract tests).
- `mvnw.cmd -DskipTests test`: Java 17-target source and test compilation passed.
- `git diff --check`: passed.

PostgreSQL integration tests and a controlled Mailpit/Gmail SMTP delivery check were not run in this environment; local PostgreSQL ports 5432/5433 were closed. Python contract tests could not run because neither Python nor the Python launcher is installed. A structural check confirmed all 67 OpenAPI operations declare the intended public or bearer security. CI/reviewer should run the database, SMTP, and OpenAPI validator checks before merge.

## A5 Boundary

Frontend login/activation/profile screens and browser token storage remain A5. A6 backend guards and the bearer-auth OpenAPI contract are included in this implementation.
