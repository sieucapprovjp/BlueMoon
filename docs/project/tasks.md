# Tasks

This file tracks repository-level work until the team adopts an issue tracker. Keep tasks small and link them to PRD requirements where possible.

## Backlog

Lane labels refer to [`team_plan.md`](team_plan.md): A = account/authentication, B = apartment ownership/occupancy, C = person/household core, D = temporary absence/residence, E = fees/collection/statistics.

- [ ] [All] Agree on the first-release scope and acceptance criteria.
- [ ] Continue the contract-first workflow: each lane defines its API resources in `contracts/openapi.yaml` before implementation (next: cross-lane review of the drafted contracts).
- [ ] [B] Review the B1 ownership and occupancy contract in [`contracts/openapi.yaml`](../../contracts/openapi.yaml).
- [ ] [B/C] Verify ownership and occupancy through the real C3 household creation, membership, and closure APIs when C3 is implemented. The B3 backend currently uses the documented V2 reference-service boundary and isolated test fixtures.
- [ ] [D] Define the temporary absence/residence API and decide the FR-RES-007 authority export format with the project leader; implement after membership and occupancy exist.
- [ ] [E] Implement payment receipts, allocations, reversals, contribution receipts, and statistics after charges exist (ADR-008).
- [ ] [A] Define the authentication API contract (issue, activate, login, refresh, logout, profile, password change, password reset) in `contracts/openapi.yaml` before implementing authentication (ADR-004 through ADR-006, ADR-009, ADR-012).
- [ ] [A] Configure Gmail SMTP delivery (app password through environment variables, Mailpit for local testing) and implement send-failure feedback and recovery for staff activation (FR-AUTH-007, ADR-012).
- [ ] [A] Implement the policy-dependent acceptance criteria in PRD sections 9.2–9.3 (password-policy boundaries, send-failure recovery, reset flow) during authentication implementation (FR-AUTH-004 through FR-AUTH-015). The logical account database model is approved in ADR-009.
- [ ] [A] Implement the idempotent, concurrency-safe initial administrator bootstrap after the account schema and email delivery are approved: backend-only enable/email settings, empty-store guard, pending `ACCOUNT_ADMIN`, post-commit activation email, safe logging, and explicit pending-admin recovery (ADR-006; FR-AUTH-006). Bootstrap, activation tokens, and the operator recovery option are implemented in PR #17; activation email delivery remains with the SMTP backlog item below.
- [ ] [A] Implement and verify administrator-issued staff accounts, activation email, password setup, and subsequent login under the ADR-012 policies; cover invalid/expired/reused links, concurrent activation, pending-account access denial, and email failures (PRD section 9.2).
- [ ] [All] Verify the completed foundation setup on another team member's machine using `docs/development/onboarding_checklist.md`.
- [ ] [B] Add an apartment retirement history (retire/restore audit trail) when billing or reporting needs it; v1 clears `retired_at` on restore (ADR-011).

## In Progress

- [ ] [D] Review the [D2 backend and B/C reference-service handoff](plans/temporary-records-d2.md). Owner: Nguyễn Huy Hoàng; suggested reviewers: Hùng Lâm and Khánh Phùng. Backend implemented against V2; full C3/B3 flow integration and A6 authorization/actor audit remain pending.
- [ ] [D] Review the D3 frontend (`frontend/src/features/temporary-record`; see the D3 section of the [D2 plan](plans/temporary-records-d2.md)). Owner: Nguyễn Huy Hoàng. Lists, filters, registration, detail, end and cancel work against the D2 endpoints; household selection by id and the A6 role guards remain pending on C3/A6.
- [ ] [E] Review the [E1 fee-rate and contribution-campaign implementation](plans/fee-rates-campaigns.md). Owner: htran; suggested reviewer: Khánh Phùng (C). Eleven operations are implemented with backend, PostgreSQL integration tests, and the frontend slices; see the plan for the V4 actor-column decision and verification record.
- [ ] [E] Review the [E2 billing and mandatory-charge implementation](plans/fee-billing-e2.md). Owner: htran; suggested reviewers: Khánh Phùng (C) and Hùng Lâm (B, apartment boundary). Eight operations are implemented with Flyway `V5`, PostgreSQL integration tests, and the lane E read-only apartment bridge; see the plan for verification and remaining decisions.
- [ ] Review the initial repository and documentation structure.

## D1 Deliverables — Ready For Review

The overall D backlog item remains open for cross-lane contract review, the leader's export decision, and D2/D3 implementation. D1 deliverables below are drafts ready for review, not implemented endpoints.

- [x] Draft eight temporary absence/residence operations in `contracts/openapi.yaml`, including filters, pagination, lifecycle, temporal coverage, errors, and target role protection (US-POP-002/003, FR-RES-005/006, FR-AUTH-014).
- [x] Prepare the [FR-RES-007 decision packet](plans/temporary-records-d1.md) with export options, a conditional CSV recommendation, candidate fields, and questions for the leader. Export remains unapproved and unimplemented.
- [x] Add OpenAPI and temporary-record payload validation to CI. Owner: Nguyễn Huy Hoàng; suggested reviewer: Hùng Lâm.

## Done

- [x] [D] Add editing of `REGISTERED` temporary absences and residences (2026-12-13): `PATCH` operations and request schemas in the contract, merge-and-revalidate service, repository update recording `updated_by`, `Sửa` dialog on registered rows, and unit, web, PostgreSQL 18 integration and Vitest coverage. See the Edit section of the [D2 plan](plans/temporary-records-d2.md).
- [x] [A] Implement the A6 subset (2026-12-12): login, refresh, logout, `me`, account activation, JWT guards for `ACCOUNT_ADMIN`/`STAFF`, D2 actor audit, `bearerAuth` in the contract, and the frontend login, activation and route guard. Done on behalf of lane A; see the [handoff](plans/household-c3-a6.md). Staff issuing, disable/restore, profile, password change/reset, SMTP, and E1/E2 actor columns remain open under lane A.
- [x] [C] Implement C3 (nine household operations) and the C4 household screens, and replace the household UUID input in the temporary-record forms with a picker (2026-12-12). Done on behalf of lane C; PostgreSQL integration tests still need a CI run. See the [handoff](plans/household-c3-a6.md).
- [x] [E] Implement E2: billing-cycle preview/confirm with idempotent confirmation, mandatory-charge list/get/void/replacement, derived payment state, Flyway `V5` for the remaining actor columns, lane E apartment reference bridge, and 29 backend unit/web plus 6 integration cases (2026-12-12). See the [E2 handoff and verification](plans/fee-billing-e2.md).
- [x] [E] Implement E1: `fee_rate` and `contribution_campaign` backend slices with list/create/get/close and the campaign lifecycle, 83 unit/web plus 88 integration tests, Flyway `V4` making the E1 actor columns nullable until A6, and the `fee-rate` and `contribution-campaign` frontend features with list/filter/create/close and draft/edit/activate/close/cancel flows (2026-12-12). See the [E1 handoff and verification](plans/fee-rates-campaigns.md).
- [x] [E] Draft the E1 fee-rate and contribution-campaign API contract in `contracts/openapi.yaml`: eleven operations, month-boundary rate periods with overlap rejection, `DRAFT`/`ACTIVE`/`CLOSED`/`CANCELLED` campaigns, draft-only replacement, cancellation guarded by non-reversed receipts, and `contracts/tests/test_fee_rates_campaigns_contract.py` (2026-12-12). See the [handoff and open questions](plans/fee-rates-campaigns.md).
- [x] [B] Align apartment ids with the shared `@UuidV7Generated` generator while implementing ownership and occupancy.
- [x] [B] Implement B2/B3 ownership and occupancy APIs plus the B4 apartment detail/history, transfer and occupancy dialogs, occupancy-state chips, and owner/household filters (2026-12-11). See [implementation and integration handoff](plans/apartment-ownership-occupancy.md). Initial-owner entry remains deferred by the project owner's choice, and real C3 flow integration remains pending.
- [x] [C] Draft the C2 household API contract in `contracts/openapi.yaml`: nine household operations (create/list/detail, member add/end/list, head history/transfer, close), temporal and business-date rules, public-until-A6 security with target role protection, and `contracts/tests/test_households_contract.py` (2026-12-09).
- [x] [B] Draft the Wave 1 OpenAPI contract for owner transfer, ownership history, occupancy start/end, derived apartment relationships, and owner/household filters. The initial-owner change to `createApartment` follows when invariant 3 is enforceable.
- [x] Map the five members to lanes A–E in `team_plan.md` (A: Việt Hưng, B: Hùng Lâm, C: Khánh Phùng, D+E4: Nguyễn Huy Hoàng, E1–E3: htran); suggested reviewer pairs A↔B, C↔E1–E3, (D+E4)↔B; wave 1 integration coordinator: Khánh Phùng (2026-11-15).
- [x] Decide the open authentication policies (PRD open question 1) and record ADR-012: passwords of at least 8 characters with uppercase, lowercase, and digit; 30-minute access tokens with 30-day sliding refresh sessions; Gmail SMTP with app-password configuration and post-commit send-failure recovery; self-service single-use 24-hour password reset revoking all sessions; PRD sections 9.2, 13, and 14 and the lane A plan updated (2026-11-15).
- [x] Create the team feature plan with five lanes (A–E), per-lane milestones, delivery waves, and open-decision routing (2026-11-14).
- [x] Build the person feature slice from [its approved plan](plans/person-slice.md) on 2026-11-22: OpenAPI operations `listPeople`, `getPerson`, `createPerson`, `updatePerson`, `archivePerson`, `restorePerson`; backend entity/repository/service/controller with `SearchNameNormalizer` (NFD + `đ→d`), sort allowlist, Specification filter, `404`/`409`/`422` error mapping; shared `common/dto/PageMetadata`; `@WebMvcTest` controller tests, unit `SearchNameNormalizerTest`, and `@SpringBootTest` integration test with accent-insensitive search assertion. Frontend `src/features/person` with typed API boundary, TanStack Query hooks, filter/validation helpers, HeroUI table/form/filter/status-dialog components, `/people` list and form routes with shell navigation link; ~37 Vitest + React Testing Library tests.
- [x] Review the merged person slice on 2026-12-04: generate RFC 9562 version 7 ids through the new `common/id` Hibernate generator, reject page sizes outside 1–100 with `422`, scope `PersonIT` cleanup to a run-specific national-ID prefix, guard the status dialog against duplicate submits, align the frontend email rule and filter helpers with the contract, and document the sort allowlist, default order, page-size rejection, and replacement semantics of `updatePerson` in `contracts/openapi.yaml`.
- [x] Build the frontend slice for the apartment feature (list, create, edit, retire, restore) on 2026-10-24 against the approved contract: `src/features/apartment` feature module (typed API boundary, TanStack Query hooks, filter/validation helpers, HeroUI table/form/filter components, and one confirmed status dialog reused for retire and restore, with Vietnamese copy), `/apartments` list and form routes with `/` redirect and shell navigation, shared API error normalization in `src/lib/api/errors.ts`, and 42 Vitest + React Testing Library tests. `lint`, `format:check`, `typecheck`, `build`, and `test` pass; list/create/edit/retire/restore verified against the running backend.
- [x] Implement the apartment vertical slice backend and tests on 2026-10-24: OpenAPI operations `listApartments`, `getApartment`, `createApartment`, `updateApartment`, `retireApartment`, `restoreApartment`; `apartment` entity/repository/service/controller with code normalization, floor `1`–`30`, positive area, filter/pagination support, reversible retire/restore status transitions, and `404`/`409`/`422` error mapping; `@WebMvcTest` controller tests and `@SpringBootTest` integration tests pass (30 web tests, 27 integration tests) against local PostgreSQL 18.6.
- [x] Initialize the frontend application shell on 2026-10-24: Vite 8 + React 19 + TypeScript 6 scaffold, HeroUI 3 with Tailwind CSS 4, app shell (providers, router, placeholder/error pages, shared layout), Axios API boundary reading `VITE_API_ORIGIN`, Vitest + React Testing Library smoke tests, and Node 24 (`>=24 <25`) engines pinned (ADR-010).
- [x] Replace template oxlint with ESLint 9 flat config (typescript-eslint, react-hooks, react-refresh, jsx-a11y, prettier interop) and Prettier with the Tailwind class-sorting plugin; add `lint`, `format`, `format:check`, and `typecheck` scripts (2026-10-24).
- [x] Add frontend checks (lint, format, typecheck, build, tests) to CI (2026-10-24).
- [x] Verify Docker Compose startup and healthy PostgreSQL 18.6 on 2026-10-14; use local port 5433 because native PostgreSQL occupies 5432. Run Maven `verify` with JVM UTC: 12 web tests and 6 integration tests pass, including clean-schema migration and sequential `V1` → `V2` → `V3` upgrades. Local runtime is JDK 21 with Java 17 compilation target; CI retains JDK 17.
- [x] Implement the approved v1.0 schema as Flyway `V1`–`V3`: 22 tables, `btree_gist`, `pg_trgm`, UUIDv7 defaults, PostgreSQL 18 temporal constraints, receipt sequences, indexes, and sequential-upgrade integration coverage (ADR-007 through ADR-009).
- [x] Organize documentation under product, architecture, development, and project folders and update repository references.
- [x] Define the v1.0 logical database entities, ERD, field constraints, temporal relationships, search indexes, financial invariants, and migration prerequisites without creating a migration (`docs/architecture/database_schema.md`; ADR-007 through ADR-009).
- [x] Approve the temporal apartment/person/household model, including single ownership, owner/tenant/vacant occupancy, household membership/head history, and temporary absence/residence (ADR-007).
- [x] Approve monthly owner-liable mandatory charges, immutable partial/multi-charge receipts and reversals, and separate voluntary-contribution receipts (ADR-008).
- [x] Approve independent staff accounts, normalized email, one administrator, staff disable/restore, and hashed rotating refresh-session persistence (ADR-009).
- [x] Approve an explicit, configuration-driven initial administrator bootstrap that only runs against an empty account store and uses email activation without a preset password (ADR-006).
- [x] Approve expiring, single-use staff activation links delivered by email, with staff choosing their own password; record flow and acceptance criteria (ADR-005). Implementation and remaining policies stay in the backlog.
- [x] Approve email as the unique login identifier, a 24-hour activation-link lifetime, and administrator-issued replacement links that invalidate all prior links (ADR-005).
- [x] Approve internal account provisioning: initial administrator, administrator-issued staff accounts, and staff first-use activation/password setup; exclude public/resident registration (ADR-004). Implementation details remain in the backlog.
- [x] Create the initial project documentation scaffold.
- [x] Select the frontend, backend, database, API, test, and tooling stack.
- [x] Record the stack decision in `docs/architecture/decisions.md`.
- [x] Finalize framework versions, npm usage, authentication libraries, and Render deployment.
- [x] Define the product problem, target users, and draft requirements in `docs/product/prd.md`.
- [x] Create the v1.0 use case model with deferred v2.0 scope.
- [x] Define foundation milestone 1: feature-oriented structure, local configuration, shared API conventions, migration coordination, and the five-member team workflow (ADR-003).
- [x] Initialize the Java 17 / Spring Boot backend with Maven Wrapper, health endpoint, shared errors, request IDs, CORS, and default-deny security.
- [x] Add PostgreSQL 18 Compose configuration, Flyway wiring, and schema validation without unapproved domain tables.
- [x] Add backend verification to CI and document Windows/macOS/Linux local commands.
- [x] Verify milestone 2: Maven `verify` passed on Java 17 with 12 web tests and 1 integration test against a temporary PostgreSQL 18.6 instance; executable JAR built.
