# Final Review And Hardening — 2026-12-13

Review of lanes A–E on `main` at `3373c87` (after PR #22), run against PostgreSQL 18.7.
It answers the open risks listed by the project leader and records what was changed.

## Risks

| # | Risk | Result |
| --- | --- | --- |
| 1 | Cross-review not closed (B1, C3/C4, D2/D3, E1, E2, lane A) | **Open.** Reviews need people, not code. The reviewer pairs remain in `team_plan.md`; the items stay in `tasks.md`. |
| 2 | No B–C–D run on real data | **Closed by test.** `CrossLaneFlowIT` drives one continuous story through the HTTP API: create people, apartment, household with a member, occupancy, temporary absence and residence, head transfer, owner transfer, billing for the new owner, then moving out and closing the household. It found no defects; it did confirm the closing order the rules enforce (see below). |
| 3 | Flyway `V6` may collide | **No collision.** `V1`–`V6` are contiguous on `main` and `V6` is the password-reset token table. E3/E4 need no migration. The next author must take `V7` and rebase if another branch already did. |
| 4 | Actor columns of E1/E2 (and B, C) not written | **Fixed for E1/E2.** Fee rates, campaigns, billing cycles and mandatory charges now record `created_by`, `updated_by`, `confirmed_by` and `voided_by` from the signed-in account; integration tests assert it. Lanes B/C/D already record the actor through `CurrentActor`. The columns stay nullable (V4/V5) so rows created before A6 remain valid. |
| 5 | Disabled account's access token valid up to 30 minutes | **Fixed.** `JwtAuthenticationFilter` checks `account.status = 'ACTIVE'` on each authenticated request (one primary-key lookup, `ActiveAccountChecker`); `DisabledAccountTokenIT` covers disable, restore and unknown accounts. Logging out does not invalidate the access token itself; it still lives until it expires. |
| 6 | Leader decisions: FR-RES-007 export format; real fee rates | **Open, not guessed.** No export is implemented and no rate is entered. |

## Behaviour confirmed by the cross-lane run

- A new apartment has no owner. The API offers no way to enter the first owner
  (deferred by the project owner, [B plan](apartment-ownership-occupancy.md)), so the
  first ownership period must be imported, and billing returns
  `APARTMENT_WITHOUT_OWNER` until it is. This is the largest gap for a first real
  deployment and needs a decision from lane B and the leader.
- An owner transfer splits the household's occupancy at the transfer date; the
  current occupancy has a new id.
- Moving a household out follows a strict order: end temporary absences and
  residences, end the apartment occupancy, end the non-head members, end the head,
  then close the household. Ending in another order is rejected with `409`/`422`
  rather than leaving inconsistent data.

## Verification

- Backend `mvnw verify` on PostgreSQL 18.7: all tests pass, including the new
  `CrossLaneFlowIT`, `DisabledAccountTokenIT` and the actor assertions in the E1/E2 ITs.
- Contract tests and the frontend are unchanged by this branch.

## Update 2026-12-14

- Risk 1 (cross-review) is **closed** by [ADR-015](../../architecture/decisions.md): the cross-lane test, this review and CI stand in for per-pair sign-off.
- Risk 6 is **closed**: the FR-RES-007 CSV export (ADR-013) and the opt-in operating rates (ADR-014) shipped in PR #27, and the first owner of an apartment can now be entered through the API, so the "largest gap" above no longer applies.
- Re-run after PR #27 (`main` at `b1c4eae`): 56 contract tests, 249 backend unit/web tests, and the frontend lint, format, typecheck, build and 238 tests pass. The PostgreSQL `*IT` suites run in CI.
