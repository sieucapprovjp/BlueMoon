# Decision Log

Use this log for decisions that affect architecture, product behavior, dependencies, security, data, or team workflow.

## Decision Template

```text
## ADR-NNN: Title

- Date: YYYY-MM-DD
- Status: Proposed | Accepted | Superseded | Rejected

### Context
Why a decision is needed.

### Options
The realistic alternatives considered.

### Decision
The selected option.

### Consequences
Benefits, costs, risks, and follow-up work.
```

## ADR-001: Establish The Documentation-First Repository Structure

- Date: 2026-09-26
- Status: Accepted

### Context

Bluemoon does not yet have an approved product direction or technology stack.

### Decision

Create product, architecture, API, data, testing, setup, and workflow documents before application initialization.

### Consequences

The team has explicit places to record future choices. Placeholder content must be replaced as decisions are approved, and implementation should not assume technologies that remain undecided.

## ADR-002: Select The Final Application Stack

- Date: 2026-09-26
- Status: Accepted

### Context

Bluemoon needs a typed web frontend, a structured Java backend, relational persistence, contract documentation, automated tests, and repeatable local and CI tooling.

### Options

Individual alternatives were not recorded before the stack was selected.

### Decision

Use the following stack:

- Node.js 22 LTS, npm, React 19, TypeScript 6, Vite 8, HeroUI 3, Tailwind CSS 4, React Router 8, Axios 1, and TanStack Query 5 for the frontend.
- Java 17, Spring Boot 3.5.16, Maven, Spring Web, Spring Data JPA, Spring Validation, Spring Security, JJWT 0.13.0, and Flyway for the backend.
- PostgreSQL 18 for persistent data.
- REST, OpenAPI 3, springdoc-openapi 2.9.1, and Swagger UI for the API.
- JUnit 5, Mockito, Spring Boot Test, Vitest, and React Testing Library for tests.
- ESLint, Prettier, Docker Compose, and GitHub Actions for development tooling.
- Render Static Site, Render Web Service, and Render PostgreSQL for production deployment.

### Consequences

The repository will contain independently built frontend and backend applications connected by the OpenAPI contract. Frontend dependencies use npm and are locked by `package.json` and `package-lock.json`. Database changes require Flyway migrations. GitHub Actions must run Maven and npm checks after initialization. Major framework upgrades require a new architecture decision, and agents must not independently upgrade Java, Spring Boot, React, HeroUI, or PostgreSQL.

## ADR-003: Establish The Shared Foundation For A Five-Member Feature Team

- Date: 2026-09-26
- Status: Accepted

### Context

The project owner requested implementation of the shared-conventions milestone and confirmed that five members divide work by feature rather than by frontend/backend. The applications remain uninitialized; product questions in the PRD are still open.

### Decision

- Each feature has one owner responsible for both applications, contract, schema changes, tests, and documentation, plus one reviewer. An integration coordinator is selected from the same five members for each milestone.
- Organize both applications by feature, with the technical shared boundaries and planned paths documented in `architecture.md`, `backend.md`, and `frontend.md`. Use `vn.bluemoon` as the backend root package.
- Integrate small reviewed PRs into `main`; coordinate changes to dependencies, shared configuration, contracts, and migrations according to `docs/development/team_workflow.md`.
- Run applications on the host and PostgreSQL in Compose for local development. Default ports are frontend `5173`, backend `8080`, and PostgreSQL `5432`. `docs/development/setup.md` defines the environment loading requirements to implement during scaffolding.
- Adopt the API conventions in `api.md`: zero-based optional pagination with a default size of 20 and maximum of 100, an operation-defined sort allowlist, and typed validation details. Paginated collection results contain `items`, `page`, `size`, `totalElements`, and `totalPages`; other successful responses keep their operation-specific shape.
- Reserve sequential Flyway versions centrally before parallel feature work; merge and apply them in order, retaining immutability once shared.

### Consequences

Members can develop complete features within consistent boundaries. The foundation convention documents and shared OpenAPI components are ready for application initialization. They do not approve new product endpoints, database entities, search capabilities, account policies, or authentication-token behavior. Those still require the corresponding PRD decisions.

Actual owner/reviewer assignments are pending. Branch protection, CI enforcement, launchers, and runtime configuration must be implemented in later foundation milestones; this decision does not claim those controls are already active.

## ADR-004: Provision Internal Staff Accounts Through An Administrator

- Date: 2026-09-29
- Status: Accepted

### Context

The source requires account registration while also referring to provided Management Board accounts. The project leader, who confirms product requirements, selected option A: an internal system with an initial administrator who issues staff accounts.

### Options

- A: Internal administrator-issued staff accounts, followed by staff first-use activation/password setup.
- B: Resident self-registration alongside separately provisioned staff accounts, requiring expanded product scope.

### Decision

- Adopt option A. Management Board staff remain the product's users; residents do not receive login accounts.
- Establish an initial account administrator; ADR-006 later specifies its bootstrap mechanism.
- Only the account administrator may issue staff accounts. Ordinary staff cannot issue accounts, and public self-registration is unavailable.
- Staff complete first-use activation/password setup before normal access; the delivery and activation mechanism is still to be specified.
- Interpret the registration requirement as this internal provisioning flow and retain its traceability through US-AUTH-004 and FR-AUTH-004 through FR-AUTH-006.

### Consequences

The provisioning direction is approved, not implemented. At the time of this decision, account fields, login identifier, bootstrap, credential delivery, activation details, business permissions beyond account issuance, and token lifecycle remained open. This decision does not authorize account deletion, locking, password recovery, or granting administrator privileges to additional users. Define those behaviors if needed before implementation. API endpoints and database entities will be specified after the relevant details are agreed; this documentation change adds neither.

Follow-up: ADR-005 resolves activation and delivery; ADR-006 resolves bootstrap; ADR-009 resolves account fields, email canonicalization, role cardinality, disable/restore, and refresh-session persistence. Password policy, token lifetimes, provider/failure handling, password recovery, and API shapes remain open.

## ADR-005: Activate Staff Accounts Through Emailed Links

- Date: 2026-09-30
- Status: Accepted

### Context

After approving administrator-issued internal accounts, the requirement decision-maker selected activation links instead of temporary passwords and requested account delivery by email.

### Options

- Temporary password, followed by a mandatory first-use password change.
- Expiring, single-use activation link, through which the staff member sets their own password; delivered by email.

### Decision

- Adopt email-delivered activation links for staff accounts issued under ADR-004.
- The administrator supplies the staff recipient's email address. The system sends access instructions and the activation link; it does not generate or email a temporary password for this flow.
- The account awaits activation and cannot log in normally until the staff member successfully sets their password through a valid link.
- The link expires and supports one successful password setup only. Opening it alone does not activate the account or consume the link. Invalid, expired, and consumed links cannot set or change a password.
- The staff email is the unique login identifier for the account.
- Each activation link is valid for 24 hours from issuance.
- An account administrator may send a replacement activation link while the account remains unactivated. Issuing a replacement invalidates every earlier activation link for that account, and the replacement receives its own 24-hour validity period.
- After activation, the staff member logs in with their chosen password.
- The backend owns activation and email dispatch. An email delivery integration is approved; its provider is not yet selected.

### Consequences

This refines ADR-004 and adds FR-AUTH-007 through FR-AUTH-009 for activation-email delivery, email login identity, and replacement links. PRD section 9.2 records acceptance criteria. It is a requirements decision, not an implemented feature; no emails have been sent as part of recording it.

Email is required for delivery and is the unique login identifier. Link lifetime and replacement behavior are decided above. Do not treat email-provider acceptance as proof of inbox delivery. Plan a controlled delivery check alongside activation tests when implementing the feature. ADR-009 later resolves canonicalization, account fields, roles, disable/restore, and refresh-session persistence; password policy, token lifetimes, provider/failure handling, password recovery, and API/mail configuration remain open.

Follow-up: ADR-006 resolves the initial administrator bootstrap mechanism, and ADR-009 resolves the schema-affecting account/session items.

## ADR-006: Bootstrap One Initial Administrator From Runtime Configuration

- Date: 2026-09-30
- Status: Accepted

### Context

Internal account provisioning requires an initial administrator before any administrator exists to issue accounts. The project leader agreed that the system should establish one initial administrator, while credentials must not be hard-coded or committed.

### Options

- Commit a fixed administrator email and password in source code or a Flyway data migration.
- Create the initial administrator from explicit backend runtime configuration only when the account store is empty, then use the normal email activation flow.
- Require a developer or operator to insert the first account directly into PostgreSQL.

### Decision

- Use an explicit, backend-only runtime setting to enable bootstrap and provide the initial administrator email. Bootstrap is disabled by default.
- After the approved account schema exists, application startup checks the account store inside a transaction. When it is empty, the backend creates exactly one pending account with the `ACCOUNT_ADMIN` role and the configured email.
- The backend creates no preset password. After the transaction commits, it sends the normal single-use activation link defined by ADR-005, valid for 24 hours.
- If any account already exists, bootstrap performs no account creation, reset, role change, email change, or automatic token rotation. Keeping the configuration present must therefore be harmless, although operators remove or disable it after initialization.
- Database uniqueness constraints plus a transactional implementation must prevent duplicate bootstrap accounts during concurrent starts.
- The bootstrap is application behavior, not a Flyway data seed, and it exposes no public HTTP endpoint.
- If the initial account remains pending because its link expired or email delivery failed, an explicit operator-only recovery command may rotate its activation token and send a replacement. Recovery is permitted only while no activated account administrator exists. Its exact invocation will be documented with the implementation and deployment configuration.
- Logs may identify whether bootstrap was skipped, created, or failed and may include the target email. They must never expose passwords, raw activation tokens, or mail-provider credentials.

### Implementation Outline

1. Define backend configuration properties for bootstrap enablement and administrator email. Do not use a `VITE_` variable or expose them to the frontend.
2. Add the approved account and activation-token schema through a reserved Flyway migration. Store only a cryptographic hash of each random activation token.
3. In the account feature, implement a transactional bootstrap service invoked after migrations complete. Repositories enforce the empty-store check and uniqueness constraints.
4. Publish an internal event only after the account and token transaction commits. The email adapter builds a frontend activation URL containing the raw token and sends it; the raw value is never logged or persisted.
5. The activation endpoint hashes the presented token, verifies pending status, 24-hour expiry, invalidation and single use, hashes the chosen password, activates the account, and consumes the token atomically.
6. Implement the recovery operation as an operator command rather than an unauthenticated web endpoint. It uses the same replacement-token rules and refuses to run after any administrator becomes active.
7. Verify empty and nonempty stores, concurrent startup, repeated startup, successful activation, expired/used token rejection, email failure, recovery, and secret-free logs.

### Consequences

The repository contains no default administrator password, and the initial administrator follows the same activation security rules as later staff. ADR-009 later approves the account schema and email canonicalization. Implementation still depends on password policy, token lifetimes, mail provider/failure behavior, and the activation API. Planned runtime property names belong in setup documentation and `.env.example` only when the code consumes them.

## ADR-007: Model Apartments, People, And Households As Temporal Relationships

- Date: 2026-10-03
- Status: Accepted

### Context

BlueMoon must retain apartment, owner, resident, household, population-change, temporary-absence, and temporary-residence information. An apartment can change owner or household, its owner may live elsewhere, it may be occupied by a tenant household, and it may be vacant. Storing only current foreign keys would lose the history required by the product, while duplicating a generic population-change log would allow contradictory records.

### Options

- Store only the current owner, household, and member values on master records.
- Store current values plus a separately entered generic population-change log.
- Store effective-dated ownership, occupancy, membership, and household-head relationships and derive population changes from those histories.

### Decision

- Use separate `person`, `apartment`, and `household` master entities. Accounts remain independent from people managed by the resident feature.
- An apartment has one owner at a time, and a person owns at most one BlueMoon apartment at a time. Ownership does not imply residence. An owner must have a normalized email and unique CCCD.
- A household exists independently of an apartment. A household and apartment each participate in at most one occupancy at a time, classified as `OWNER_OCCUPIED` or `TENANT`; no active occupancy means that the apartment is vacant.
- A person belongs to at most one household at a time. Each active household has exactly one current head who is a current member and has email and CCCD. v1.0 does not record relationship labels such as spouse or child.
- Preserve ownership, occupancy, membership, and household-head history as half-open date ranges. Derive population changes from these histories rather than creating a `population_change` table.
- A person requires only a full name. Gender, phone, normalized email, and CCCD are optional unless the person is a current owner or household head. CCCD is unique when present.
- An apartment stores a unique code, floor from 1 through 30, and positive area. Current vacancy and occupancy classification are derived, not separately editable.
- A temporary absence belongs to a current household member. A temporary residence belongs to a person and the apartment/household receiving them but does not create household membership. Both retain registered dates, actual end, location, reason, and `REGISTERED`, `ENDED`, or `CANCELLED` lifecycle.
- Do not hard-delete master or historical domain data. Close temporal relationships and archive master records only when no active relationship prevents it.
- Use PostgreSQL 18 `daterange`, `WITHOUT OVERLAPS`, and temporal `PERIOD` foreign keys where they express the invariant. Use UUIDv7 identifiers, the standard `btree_gist` support required by the temporal keys, and a normalized name plus trigram index for accent- and case-insensitive contained-name search.

### Consequences

The approved model represents owner-occupied, tenant-occupied, and vacant apartments without conflating owner and resident. Database constraints can reject overlapping ownership, occupancy, membership, and household-head ranges. Cross-table completeness rules—such as an owner/head having email and CCCD and every active household having a head—must also be enforced in the same backend transaction and verified by integration tests. v1.0 does not support co-ownership, one person owning multiple BlueMoon apartments concurrently, one household occupying multiple apartments concurrently, or one person belonging to multiple households concurrently.

## ADR-008: Use Immutable Charges And Receipts For Fee Collection

- Date: 2026-10-03
- Status: Accepted

### Context

The PRD requires monthly area-based mandatory fees, voluntary contribution campaigns, household collection, and statistics, but previously left fee lifecycle, partial payment, reversals, and payment methods open. Mutable totals or a single paid flag would not support partial payment, multiple-charge receipts, or auditable corrections.

### Options

- Recalculate fees on demand and update paid totals directly on apartments or households.
- Store charges and editable receipts with a single receipt-to-charge relationship.
- Store immutable charge snapshots, multi-line receipt allocation, and separate reversal records.

### Decision

- v1.0 has two fixed mandatory fee codes: `SERVICE_FEE` and `MANAGEMENT_FEE`. Their VND/m²/month rates are effective-dated and non-overlapping. Service rates remain within the source-stated 2,500–16,500 range and management rates are at least the source-stated 7,000. No initial rate is seeded.
- An authorized user previews and confirms one idempotent billing cycle per month with a due date. Confirmation atomically creates two charges for every non-retired apartment, including vacant apartments.
- The debtor is the owner at the first calendar day of the month. Mid-month ownership changes do not prorate or transfer that month's charge.
- Billing months and date-based eligibility use the building timezone `Asia/Ho_Chi_Minh`; stored instants remain UTC.
- Each charge snapshots its apartment, owner, area, rate, type, and amount. Amount equals area times rate, rounded to whole VND with `HALF_UP`.
- A receipt uses cash or bank transfer, preserves the payer name, optionally links an existing person, and may allocate positive amounts across multiple charges. Multiple receipts may partially pay one charge. The system rejects receipt-total mismatches and overpayment.
- Confirmed charges, receipts, and allocations are immutable and are never hard-deleted. A mistaken receipt is neutralized by one separate reversal with actor, time, and reason. A charge may be voided only when no effective allocation remains and may be linked to one replacement charge.
- Voluntary campaigns do not create debt. A separate contribution receipt records one campaign, the household/apartment context, payer, collector, and amount. Mandatory and voluntary items never share a receipt.
- Contribution campaigns have `DRAFT`, `ACTIVE`, `CLOSED`, or `CANCELLED` lifecycle, a date range, and optional target and suggested amounts.
- v1.0 excludes overpayment, refund, mixed receipts, and persistent summary tables. Net statistics derive from charges and non-reversed receipts.
- Human-facing receipt numbers use independent monotonic sequences formatted as `PAY-0000000001` and `CON-0000000001`.

### Consequences

The data model supports partial payment, a single payment across charges, audit-preserving correction, and accurate historical calculations after rate, area, or owner changes. Backend services must lock affected charges and validate allocation sums in one transaction. Statistics report amount due, net collected, outstanding, and collection rate by month/type, and net campaign contributions by campaign/time range. Refund behavior requires a future requirement and schema decision.

## ADR-009: Persist One Administrator, Staff Accounts, And Rotating Refresh Sessions

- Date: 2026-10-03
- Status: Accepted

### Context

ADR-004 through ADR-006 approve internal provisioning, email activation, and one bootstrap administrator but left account fields, email canonicalization, disabling, role cardinality, and refresh-session persistence open. These choices affect the first schema even though token lifetimes and API shapes remain future work.

### Options

- Link every account to a resident `person` and use access tokens without persisted sessions.
- Keep accounts independent, allow dynamic roles, and persist one refresh token per account.
- Keep accounts independent with two fixed roles, one administrator, hashed rotating refresh sessions, and auditable status changes.

### Decision

- `account` is independent from resident/person data and stores normalized login email, full name, optional phone, password hash, role, and lifecycle status.
- Normalize account and person emails by trimming and lowercasing before persistence. Account email is unique after normalization.
- The fixed roles are `ACCOUNT_ADMIN` and `STAFF`. Exactly one `ACCOUNT_ADMIN` may exist and it is created only by the ADR-006 bootstrap. It may issue only `STAFF` accounts; v1.0 has no administrator transfer or additional administrator grant.
- Account statuses are `PENDING_ACTIVATION`, `ACTIVE`, and `DISABLED`. The administrator can disable and restore staff accounts. Each transition retains the actor, time, previous/new status, and reason.
- A user may update their own full name and phone but cannot change their own email, role, or status.
- Activation tokens and refresh tokens are persisted only as cryptographic hashes. Activation-token expiry, use, invalidation, and replacement follow ADR-005.
- Use per-session rotating refresh tokens with rotation lineage, expiry, last use, and revocation. Reuse of a rotated token revokes the affected token family. Disabling an account revokes all of its sessions. A password change revokes every other session and replaces/retains only the current session according to the later API flow.
- Do not hard-delete accounts, activation history, status events, or session history.

### Consequences

The account schema can support activation, concurrent-device sessions, logout/revocation, disable/restore, and security investigation without coupling staff accounts to population data. Password policy, access/refresh-token lifetimes, email provider and failure feedback, password recovery, and endpoint contracts remain open because they do not alter the approved entity relationships. Raw passwords and tokens must never be logged or persisted.

## ADR-010: Use Node.js 24 LTS As The Frontend Runtime

- Date: 2026-10-19
- Status: Accepted

### Context

ADR-002 and `tech_stack.md` selected Node.js 22 LTS as the frontend runtime before any frontend application exists. The development machine prepared for frontend initialization runs Node.js 24.14.1 with npm 11.11.0. By 2026-10-19, Node.js 24 is the current LTS line, and all approved frontend dependencies (React, Vite, HeroUI, Tailwind CSS, React Router, Axios, TanStack Query, Vitest, ESLint, Prettier) support it. Holding the repository on Node 22 LTS would require a team member to install and maintain a second runtime mismatched with the rest of the toolchain.

### Options

- Require all members to install Node.js 22 LTS to match the recorded stack.
- Raise the recorded stack to Node.js 24 LTS and record it as an accepted architecture decision.

### Decision

- Use Node.js 24 LTS and the npm release supplied with it as the frontend runtime and package manager, replacing the Node.js 22 LTS selection in ADR-002.
- CI and documentation must pin Node.js 24 LTS after frontend initialization.
- The runtime version change does not alter any application dependency, framework version, or product behavior.

### Consequences

Developers keep a single current LTS runtime; the discrepancy between the documented and installed runtime is resolved before the first `npm ci`. ADR-002's original wording remains as history; this decision supersedes it for the Node.js version only. If Node.js 24 LTS reaches end of maintenance before the remaining milestones complete, a later decision must select the successor LTS line.

## ADR-011: Allow Reversible Apartment Retirement In v1

- Date: 2026-10-24
- Status: Accepted

### Context

The apartment slice originally exposed only `POST /api/v1/apartments/{id}/retire`, making retirement one-way. `apartment.retired_at` is already a nullable timestamp, and listing, filtering, and future billing/occupancy work derive "active" from `retired_at IS NULL`, so an operator who retires the wrong apartment (or finishes a temporary closure) would otherwise need a manual database change.

### Options

- Keep retirement one-way in v1 and require a manual database fix for mistakes.
- Add a restore operation that clears `retired_at`, without keeping history.
- Add a retirement-history table and derive current state from it (deferred: needs a new table and migration).

### Decision

- Expose `POST /api/v1/apartments/{id}/restore` (`restoreApartment`) returning `200 ApartmentResponse`, `404 RESOURCE_NOT_FOUND` when the apartment does not exist, and `409 DATA_CONFLICT` when it is already active.
- Treat retire and restore as status transitions on `apartment.retired_at`: retire sets the timestamp, restore clears it. v1 keeps no history, so restoring discards the previous retirement timestamp.
- Keep `retiredAt` nullable and omitted from `ApartmentResponse` while the apartment is active; clients must treat a missing value as active.
- Expose one confirmed status action per apartment row: "Ngưng" for active apartments and "Khôi phục" for retired ones.

### Consequences

Operators can undo a retirement immediately without a schema change, and every consumer keeps deriving status from `retired_at`. The trade-off is lost audit information about when an apartment was retired and restored; if billing, reporting, or compliance later needs that trail, a new ADR should add a status-history table consistent with ADR-007's temporal model. Concurrent retire/restore requests are resolved by the 409 rules, and clients refresh the list after either mutation.

## ADR-012: Set Authentication Password, Token, And Email-Delivery Policy

- Date: 2026-11-15
- Status: Accepted

### Context

ADR-004 through ADR-006 and ADR-009 approved internal provisioning, emailed activation links, one bootstrap administrator, and hashed rotating refresh sessions, but left four policies open: password validation, access/refresh-token lifetimes, the email provider with send-failure handling, and whether self-service password recovery exists (PRD open question 1). Lane A cannot implement the authentication contract and backend until these are set, so the project leader decided them directly on 2026-11-15.

### Options

- Password: length-only, length plus composition rules, or length plus a common-password blocklist.
- Tokens: short access tokens with short refresh sessions, medium access tokens with long refresh sessions, or very short access tokens with daily refresh.
- Email: a fixed Gmail SMTP app password, configurable SMTP with a local capture service, or a third-party email API.
- Recovery: none in v1 with administrator assistance, or a self-service emailed reset link.

### Decision

1. Password policy: minimum 8 characters with at least one uppercase letter, one lowercase letter, and one digit, enforced at activation, password change, and password reset. No other composition or history rules in v1.
2. Token lifetimes: access tokens live 30 minutes. Refresh sessions live 30 days measured from the last use (sliding), rotate on every refresh per ADR-009, and reuse detection revokes the token family.
3. Email delivery: Gmail SMTP (`smtp.gmail.com:587`) authenticated by a Gmail app password supplied through backend-only configuration (environment variables only; never in source, migrations, or logs). For local testing the same configuration may point at a local capture service such as Mailpit; deployed environments use Gmail.
4. Send-failure handling: the send attempt runs after the database transaction commits, so it cannot roll back account or token creation. The issuing and bootstrap operations report the send outcome (sent/failed). A failure leaves the account `PENDING_ACTIVATION` with a valid 24-hour link, is logged without credentials or raw tokens, and is recovered by the administrator sending a replacement activation link (ADR-005) or, for the initial administrator, the operator recovery command (ADR-006).
5. Password recovery: v1 includes self-service reset. `requestPasswordReset` accepts any submitted email and always responds identically (no account enumeration), and emails a single-use 24-hour reset link only for `ACTIVE` accounts. `resetPassword` validates the same password policy, consumes the token, and revokes every refresh session of that account. Replacement activation links stay limited to unactivated accounts (ADR-005); `PENDING_ACTIVATION` and `DISABLED` accounts keep using the existing activation paths.

### Consequences

Lane A can implement A2–A6 without further product decisions. The contract gains two public operations, `requestPasswordReset` and `resetPassword`, whose anti-enumeration semantics must be preserved in every response. Public reset endpoints need basic throttling; the exact mechanism is decided in the A2 contract PR. The 30-day sliding refresh session favors convenience on trusted devices, so losing a device requires the administrator to disable the account, which revokes all sessions per ADR-009. Gmail app passwords depend on the Google account owner enabling two-step verification and generating the app password outside the application.

## ADR-013: Provide CSV Exports For Competent Authorities

- Date: 2026-12-13
- Status: Accepted (decided by the delegate of the project leader, who asked the delivery team to choose; revisit if the receiving authority requires another format)

### Context

FR-RES-007 requires that the Management Board can retrieve resident and population information for competent authorities. PRD open question 4 and the [D1 decision packet](../project/plans/temporary-records-d1.md) listed four options (retrieval only, CSV, XLSX, PDF/official form) and named no recipient template. XLSX and PDF would need an approved template and a library; neither exists.

### Decision

1. **Format:** CSV, UTF-8 with a byte-order mark so Excel reads Vietnamese correctly, comma delimiter, header row, CRLF line ends, RFC 4180 quoting. Cells that begin with `=`, `@`, a tab or a carriage return, or with `+`/`-` when they are not plain numbers, are prefixed with an apostrophe to prevent spreadsheet formula injection. Headers and status labels are Vietnamese.
2. **Datasets (three `GET` downloads):** the resident roster as of a business date (`/api/v1/households/export`: household members plus temporary residents, with head flag and temporary-absence presence), temporary absences (`/api/v1/temporary-absences/export`) and temporary residences (`/api/v1/temporary-residences/export`). The temporary-record exports accept the same filters and overlap semantics as the list operations.
3. **Fields:** full name, gender, CCCD and phone, because declarations to authorities identify the person; email is never exported. Apartment code, household id, dates, status, place and reason are included for temporary records.
4. **Defaults:** cancelled records were never in force, so they are exported only when `status=CANCELLED` is requested. Names and codes are current values, not historical snapshots.
5. **Limit:** at most 20,000 rows. A larger result fails with `422 EXPORT_TOO_LARGE`; it is never truncated and never limited to the visible UI page.
6. **Access and audit:** `ACCOUNT_ADMIN` and `STAFF`, like the underlying lists. Each export writes one application-log line with the dataset, row count and acting account. No audit table is added in v1.

### Consequences

The leader can hand the files to an authority without new infrastructure. An official form or XLSX remains possible later by adding a dataset or format; it does not change these operations. The exported CCCD and phone numbers are personal data: the files are downloaded to the operator's machine, so operators must treat them as confidential. A durable audit trail and retention policy would need a schema change and a new ADR.

## ADR-014: Set The Initial Operating Fee Rates

- Date: 2026-12-13
- Status: Accepted (decided by the delegate of the project leader, who asked the delivery team to choose; these are working rates, not market data)

### Context

FR-FEE-003 limits service rates to 2,500–16,500 VND/m²/month and management rates to at least 7,000, and says no rate is seeded until an approved rate is configured. PRD open question 3 asked which rates are entered before the first billing cycle. The source material states a management fee "from 7,000 VND/m²" for BlueMoon and a service range, but no BlueMoon service rate.

### Decision

1. `MANAGEMENT_FEE`: **7,000 VND/m²/month**, the stated BlueMoon floor.
2. `SERVICE_FEE`: **5,000 VND/m²/month**, inside the permitted range and below its midpoint, so the first bills stay modest.
3. Both effective from **2027-01-01** with no end month.
4. The rates are entered by the backend on a first deployment only when `APP_FEE_DEFAULT_RATES_ENABLED=true` (default `false`, like the administrator bootstrap). A fee code that already has any rate is never touched, so later changes made in the application are kept. The values can be overridden with `APP_FEE_SERVICE_RATE`, `APP_FEE_MANAGEMENT_RATE` and `APP_FEE_RATES_EFFECTIVE_FROM`. The migrations still seed nothing.
5. Changing a rate later follows FR-FEE-003: close the current period and add a new effective-dated one. Confirmed charges keep their rate snapshot (ADR-008).

### Consequences

A deployment can bill its first month without manual rate entry. If the building committee approves different figures, set the environment values before the first start, or close and replace the rates in the application. Because charges snapshot the rate, correcting a wrong rate after a cycle is confirmed needs void and replacement of that cycle's charges.

## ADR-015: Accept Version 1.0 As Final

- Date: 2026-12-14
- Status: Accepted (decided by the delegate of the project leader, who asked the delivery team to decide and finalize)

### Context

Lanes A–E, the leader decisions of ADR-013 and ADR-014, and the final-review hardening are merged. The cross-lane run (`CrossLaneFlowIT`) and the CI suites pass. Remaining open items were the unreviewed lane hand-offs, PRD open questions 2 and 5, the `TBD` non-functional targets and success metrics, and the "Draft" status of FR-AUTH-001–003.

### Decision

1. Version 1.0 is **accepted as final** and implemented as documented in the PRD, the OpenAPI contract (83 operations), `database_schema.md` (Flyway `V1`–`V6`) and the frontend features.
2. The written hand-offs and cross-lane review pairs are **closed**: the cross-lane integration test, the final review and the green CI suites stand in for the per-pair sign-off. Any later finding is handled as a normal change.
3. PRD open question 2 is answered by the contract and the frontend features. Open question 5 (the v2.0 car parking fee wording) blocked nothing in v1.0 and was answered on 2026-12-14 as part of the approved v2.0 scope (ADR-016).
4. The performance, accessibility, reliability and success-metric rows stay without numeric targets, because the source defines none and targets must not be invented. They are revisited when the Management Board gives them after first use.
5. FR-AUTH-001, FR-AUTH-002 and FR-AUTH-003 are implemented and become Accepted.
6. Not required for v1.0 and tracked as follow-ups: verification of the setup on another member's machine and an apartment retirement audit trail (ADR-011). The v2.0 scope in PRD section 8.7 was approved separately on 2026-12-14 (ADR-016 through ADR-019).

### Consequences

Changes to v1.0 behavior after this point need a new ADR or a PRD change. Production use still requires the first-deployment settings in `docs/development/setup.md` (initial administrator, optional default fee rates, SMTP, `APP_AUTH_JWT_SECRET`).

## ADR-016: Charge Monthly Parking Fees Against Registered Vehicles

- Date: 2026-12-14
- Status: Accepted (decided by htran as project owner; supersedes nothing in v1.0)

### Context

PRD §5.2 defers monthly parking-fee management to v2.0, and `FR-V2-001`/`FR-V2-002` state that fees are collected from registered resident vehicles at 70,000 VND/vehicle/month for motorcycles. The car amount was ambiguous in the source (`1.200.000 nghìn đồng/xe/một tháng`) and the project owner confirmed 1,200,000 VND/vehicle/month. v1.0 has no vehicle, registration, or per-vehicle rate entity, and `fee_rate` cannot carry these rates because it is defined per square meter. ADR-008 makes the apartment owner liable for apartment charges.

### Options

1. Reuse `fee_rate` and `mandatory_charge` with new fee codes and a zero area.
2. Add dedicated vehicle, registration, rate, and charge tables linked to the existing billing cycle and receipt model.
3. Bill parking per person, outside the apartment charge model.

### Decision

- Add `vehicle`, `vehicle_registration`, `vehicle_fee_rate`, and `parking_charge`. Plate numbers are normalized (uppercase, no spaces) and unique system-wide while a registration is open; vehicle types are `MOTORCYCLE` and `CAR`; a household may register several vehicles with no cap.
- A registration is a temporal link to a household and to the `household_occupancy` covering its period, so the billed apartment is always the apartment the household occupies.
- Parking rates are effective-dated per fee code with no overlap, no seeding, and no hard delete, mirroring `fee_rate`. `MOTORCYCLE_PARKING` is 70,000 and `CAR_PARKING` is 1,200,000 VND/vehicle/month in the source; both remain configurable.
- Parking charges are owner-liable under ADR-008: each charge snapshots the apartment, its owner on the first day of the billing month, the registration, the rate, and the amount. The registrant household is displayed but never becomes the debtor.
- Parking confirmation requires an existing confirmed `billing_cycle`, reuses it as the month key, and is idempotent per month; preview is computed and not persisted and may run before the cycle is confirmed. V9 adds nullable `parking_confirmed_at` and `parking_confirmed_by` fields to `billing_cycle`. Confirmation locks the cycle row and sets both fields even when the month has zero eligible vehicles, so retries cannot pick up registrations added after the original confirmation.
- V9 adds nullable `parking_confirmed_at` and `parking_confirmed_by` fields to `billing_cycle`. Confirmation locks the cycle row and sets both fields even when the month has zero eligible vehicles, so retries cannot pick up registrations added after the original confirmation.
- No proration: a registration covering the first day of the month is billed for the whole month, and ending a registration mid-month neither refunds nor reduces that month.
- A parking charge may be voided only when it has no non-reversed allocation. A dedicated atomic replacement operation voids the old charge and creates a linked replacement for the same month, registration, and fee code, using the rate and owner valid on the first day. Repeating the operation for the same charge is idempotent.
- Parking fee codes use their own enum and never enter `FeeCode`, which drives per-square-meter validation and the mandatory billing loop.

### Consequences

v2.0 needs one migration, a new backend package, contract operations, and frontend screens. Owner liability can differ from the registrant when a tenant registers a vehicle, so the charge screens must show both and receipts keep free-text payer fields. Because rates are snapshotted, correcting a rate after confirmation requires void and replacement of that month's parking charges.

## ADR-017: Collect Utility Charges From Provider Notices Per Apartment

- Date: 2026-12-14
- Status: Accepted (decided by htran as project owner)

### Context

`FR-V2-004` requires monthly electricity, water, and internet collection "according to notices from the corresponding service providers". The PRD excludes direct provider integration, and v1.0 has no utility entity. Two things are ambiguous: what the charge is based on, and when it becomes collectable.

### Options

1. Split a building-wide provider invoice across apartments, for example by area.
2. Record one notice per apartment, provider, utility type, and service month, entered by staff.
3. Integrate with provider APIs or import provider files.

### Decision

- Use option 2. A `utility_notice` is keyed by `(apartment, utilityType, serviceMonth, provider)` and stores the notice amount, an optional provider reference, and `reading_from`/`reading_to` for metered utilities. Only one notice for that key may be active; voided notices remain as history.
- Utility types are fixed at `ELECTRICITY`, `WATER`, and `INTERNET` for v2.0.
- A notice immediately creates one owner-liable `utility_charge` in the same transaction, with an amount exactly equal to the notice amount. An identical request for an active notice key is idempotent; a different payload for that key conflicts and must use the replacement flow. Posting is independent of `billing_cycle` confirmation, so a late notice does not require reopening a cycle.
- Posted notices are immutable except for the `ACTIVE` to `VOID` lifecycle transition. A replacement notice has the same business key and a `replaces_notice_id` link to its predecessor; a partial unique constraint permits only one active notice for that key, and each notice may have at most one replacement.
- Correcting a notice atomically voids an active predecessor and its derived charge, then creates the replacement notice and charge. A replacement may also follow a predecessor already voided without replacement. Both paths are allowed only if the prior charge has no non-reversed allocation. Repeating a replacement with the same payload is idempotent on the predecessor; a different payload conflicts. A notice may also be voided without replacement, but a new notice with that key must use the explicit replacement flow.
- A utility charge cannot be voided independently of its notice. Voiding or replacing a notice also voids its derived charge in the same transaction; an allocated charge must first have its receipt reversed.
- No provider integration, no automatic reading capture, and no building-wide allocation in v2.0.

### Consequences

Staff remain the source of utility amounts, so the system records what the provider billed rather than recomputing it. Meter readings give residents an audit trail without creating a second calculation path. Late notices appear in the month they belong to, which keeps monthly statistics aligned with provider invoices.

## ADR-018: Extend Receipts Across Fee Families Without Weakening Financial Invariants

- Date: 2026-12-14
- Status: Accepted (decided by htran as project owner)

### Context

ADR-008 established immutable charges, receipts, allocations, and reversals for mandatory fees, and `payment_allocation.mandatory_charge_id` is a single `NOT NULL` foreign key. v2.0 adds parking and utility charges that residents pay in the same visit, so restricting each receipt to one family would force multiple receipts for one payment. `FR-PAY-005` still forbids mixing mandatory fees and contributions on one receipt.

### Options

1. One allocation table per charge family.
2. One shared allocation table with a family discriminator and nullable per-family foreign keys.
3. A polymorphic charge reference without foreign keys.

### Decision

- Use option 2. `payment_allocation` gains `charge_family` and nullable `parking_charge_id` and `utility_charge_id`, and `mandatory_charge_id` becomes nullable. A `CHECK` requires exactly one target FK to be non-null and requires it to match `charge_family` (`MANDATORY`, `PARKING`, or `UTILITY`). Keep the existing unique `(payment_receipt_id, mandatory_charge_id)` constraint and add equivalent unique constraints for `parking_charge_id` and `utility_charge_id`, so a receipt cannot duplicate an allocation line to the same charge. Existing rows are backfilled as `MANDATORY` before the discriminator becomes required.
- One receipt may allocate across mandatory, parking, and utility charges. Contribution receipts remain a separate table and can never share a receipt with those families.
- Receipt numbers keep coming from the `PAY` sequence; contribution receipts keep `CON`.
- Every existing invariant carries over unchanged: allocation sums equal the receipt total, no charge is overpaid, a receipt is reversed at most once, and a charge with a non-reversed allocation cannot be voided.
- New family invariants are recorded in `database_schema.md` as items 11–15: debtor and subject snapshots, no proration, notice-derived amounts, void/replacement identity, and reversal plus contribution separation effects.

### Consequences

The change is backward compatible for existing rows (they keep `mandatory_charge_id`), but it touches the most financially sensitive table, so the migration needs `CHECK` constraints and an integration test per invariant. Statistics and the resident portal must query the three families explicitly; a shared read model keeps one receipt visible across screens.

## ADR-019: Provide A Separate Household Representative Account

- Date: 2026-12-14
- Status: Accepted

### Context

The project owner requested a resident-facing portal distinct from the Management Board application. The existing model treats residents only as managed records, while the approved household model already identifies one current head and requires that head to have a normalized email.

### Decision

- Keep staff identities in `account`; store resident identities in a separate `resident_account` table with separate activation tokens, refresh sessions, login routes, frontend session storage, and API authorization.
- A household representative is the current head of that household. Staff invite the current head using the email on the resident record; public resident self-registration is unavailable. Each household may have at most one resident account.
- Bind an invitation to the exact `household_head_term`, the head person, and the normalized email. Use the existing 24-hour, single-use activation and ADR-012 password policy. Reissuing an invitation invalidates prior activation links and resident refresh sessions.
- A head change immediately invalidates the former head's access. The new head must be invited and activate the resident account before portal access. No resident identity can access Management Board APIs, and no staff identity can access resident-only APIs.
- The portal is read-only and scoped to the current household: current member names, apartment fee information during the household's occupancy periods, and non-reversed contribution receipts for those periods. It does not expose member CCCD, phone, email, other households, or staff operations.
- Mandatory apartment fees remain the apartment owner's liability under ADR-008. The resident portal labels them informationally and does not create household debt or payment actions.

### Consequences

This decision supersedes ADR-004's exclusion of resident login accounts, without changing its internal provisioning rules for Management Board staff. It adds one Flyway migration and separate account/authentication APIs, requires a resident-only token principal and strict server-side household scoping, and adds a resident portal plus staff invitation control. Existing apartment owner liability, collection rules, and staff authorization remain unchanged.


## ADR-020: Specify The v2.0 Vehicle, Parking-Cycle, And Utility-Notice Mechanics

- Date: 2026-12-14
- Status: Accepted (implementation-level clarification of ADR-016, ADR-017, and ADR-018; no approved product decision is changed)

### Context

ADR-016 through ADR-018 fix the v2.0 product decisions: owner-liable parking charges, per-apartment utility notices, and receipts shared across fee families. Writing the contract, schema, and services exposed mechanics those ADRs leave open, and three of them interact with v1.0 behavior:

1. `billing_cycle` is created by `confirmBillingCycle` and is the idempotency key of the mandatory run. That operation returns an existing cycle without creating charges. A parking confirmation that created the cycle itself would leave the month with no mandatory charges forever.
2. A temporal foreign key from a registration to `household_occupancy` (the pattern used by `temporary_residence`) would make PostgreSQL reject ending an occupancy while a registration spans the end, breaking the v1.0 occupancy-end flow.
3. The car rate is confirmed (ADR-016), but a deployment may configure rates in any order. A missing rate for a vehicle type that has no billable vehicle must not block a month.

### Decisions

**A. Vehicle model**

- `vehicle` is a physical vehicle identified by its normalized plate; `vehicle_registration` is the temporal link to a household. One vehicle row per plate, so a vehicle can be re-registered by another household after its previous registration ends. A household may hold any number of registrations; there is no cap.
- Fields: `plate_number` (trim, uppercase, remove whitespace, `-` and `.`; then `^[0-9A-Z]{4,12}$`), `vehicle_type` (`MOTORCYCLE` or `CAR`), optional `description`. This refines ADR-016's "uppercase, no spaces" so `59A1-123.45` and `59A1 12345` cannot coexist.
- A registration stores `household_id`, `valid_period` (`[startDate, endDate)`, open-ended while current), and audit columns. `UNIQUE (vehicle_id, valid_period WITHOUT OVERLAPS)` makes "unique among open registrations" a database guarantee.
- The registration is checked against `household_occupancy` in the service when it is created (household open, occupancy covering `startDate`). It is not a database foreign key (context item 2). The billed apartment is always resolved at billing time through the household's occupancy covering the first day of the month, so a household that changes apartment carries its vehicles.
- Deregistering sets the upper bound to a supplied `endDate` (the first day outside the period, after `startDate`). Nothing is deleted. `vehicle_type` cannot change once a parking charge references one of the vehicle's registrations; a plate typo may be corrected at any time while the new plate stays unique.

**B. Parking fees**

- A vehicle is billable for month M when a registration's period contains the first day of M, the household's occupancy contains that day, and the apartment has an owner that day. No proration (D5).
- `confirmParkingCharges` requires the month's `billing_cycle` to exist (`409 BILLING_CYCLE_NOT_CONFIRMED` otherwise) and never creates one (context item 1). Charges reference the cycle and inherit its due date. Preview does not require a cycle.
- Confirmation is idempotent: if any parking charge (any lifecycle status) already references the cycle, it returns the existing set with `200` and creates nothing; otherwise it creates the charges atomically and returns `201`. A registration that starts after the first day is picked up by the next month; a missed or corrected vehicle is handled by void and replacement, never by a second confirmation.
- Confirmation is blocked with `409` and creates nothing when a billable registration cannot be resolved: no occupancy (`HOUSEHOLD_WITHOUT_OCCUPANCY`) or no owner (`APARTMENT_WITHOUT_OWNER`). Preview lists the same cases as warnings. Staff resolve them by fixing the data or deregistering.
- A rate is required only for fee codes that have at least one billable registration in the month (`409 PARKING_RATE_MISSING`). A deployment with no car registrations is never blocked by an unconfigured car rate.
- `vehicle_fee_rate` mirrors `fee_rate` with `rate_vnd_per_vehicle`: whole VND, positive, `UNIQUE (fee_code, valid_months WITHOUT OVERLAPS)`, month boundaries, no seed, no hard delete, closed rather than rewritten. The rate amounts live only in configured data; code and migrations contain neither 70,000 nor 1,200,000.
- `PARKING_CHARGE` uniqueness: one active charge per `(billing_cycle_id, vehicle_registration_id, fee_code)`.

**C. Utility notices**

- A notice is entered by staff, manually, per apartment (not per household). No import and no provider integration in v2.0; amounts are what the provider billed.
- Fields: apartment, `utility_type`, `service_month` (first day of month), `provider` (trimmed text), optional `provider_reference`, `amount_vnd`, `due_date` (on or after the service month, so overdue status is derivable like mandatory charges), optional `reading_from` and `reading_to`.
- Readings: stored for `ELECTRICITY` and `WATER`, both or neither, `reading_to >= reading_from`, scale 3; rejected for `INTERNET`. They are an audit trail and never recomputed into the amount.
- Duplicate guard: unique active notice on `(apartment_id, utility_type, service_month, lower(provider))`. A second notice for the same key returns `409 UTILITY_NOTICE_DUPLICATE`; different providers for the same month are allowed.
- Posting creates the notice and its single `utility_charge` in one transaction, snapshotting the apartment owner on the posting date (the building-timezone business date), as required by invariant 13 in `database_schema.md`. An ownerless apartment returns `409 APARTMENT_WITHOUT_OWNER`.
- Corrections: `voidUtilityNotice` voids the notice and its charge together, only when the charge has no non-reversed allocation. A replacement is a new notice that supplies `replacesNoticeId` of a voided, not-yet-replaced notice for the same apartment, type, month, and provider; amounts, readings, reference, and due date may differ. Utility charges have no independent void or edit.

**D. Reuse of the v1.0 collection system**

- Reused: `billing_cycle` (month key and due date for parking), `payment_receipt`, `payment_allocation`, `payment_receipt_reversal`, the `PAY` sequence, reversal semantics, and the lock-then-verify transaction pattern. Not reused: `mandatory_charge` and `fee_rate`, whose per-square-meter shape is wrong for these families.
- Families are distinguished by `payment_allocation.charge_family` (`MANDATORY`, `PARKING`, `UTILITY`) and by the table each charge lives in. Receipt allocation lines carry exactly one of `mandatoryChargeId`, `parkingChargeId`, `utilityChargeId`; existing clients that send only `mandatoryChargeId` are unaffected.
- A receipt locks all referenced charge rows in a fixed order (mandatory, parking, utility; ids ascending within a family) so concurrent receipts and voids cannot deadlock or interleave.
- The resident portal extends `GET /api/v1/resident/portal` with `parkingCharges` and `utilityCharges` instead of adding `GET /api/v1/resident/charges` (a superseded draft in the v2.0 plan). The change is additive and backward compatible.

**E. Database (`V8`)**

- New tables: `vehicle`, `vehicle_registration`, `vehicle_fee_rate`, `parking_charge`, `utility_notice`, `utility_charge`. Changed table: `payment_allocation` (add `charge_family` default `MANDATORY`, nullable `parking_charge_id` and `utility_charge_id`, make `mandatory_charge_id` nullable, add a `CHECK` that exactly one family column is present and matches `charge_family`, add per-family unique and index constraints).
- Every new row records its creating account. History is append-only: charges and notices are voided with actor, time, and reason; registrations end instead of being deleted; rates are closed.
- `V8` only adds objects and relaxes one `NOT NULL`; it deletes and rewrites no data, so v1.0 rows remain valid and v1.0 queries on `mandatory_charge_id` are unchanged.

### Alternatives Considered

- Let parking confirmation create `billing_cycle`: rejected, it silently disables mandatory billing for that month (context item 1).
- Separate parking `billing_run` table: rejected, the cycle plus existing-charge check provides the same idempotency without a seventh table.
- Temporal FK from registration to occupancy: rejected (context item 2); the service check plus billing-time resolution gives the same guarantee without blocking v1.0 flows.
- Store the apartment on the registration: rejected, it would go stale when the household moves.
- Separate void/replacement endpoints for utility charges: rejected, the notice is the source document, so the correction happens there.
- Edit utility notices in place: rejected by ADR-017.

### Consequences and Trade-offs

Staff confirm mandatory fees before parking fees for a month, which matches the order a billing office already works in, at the price of one extra precondition. A registration that begins after the first day waits for the next month, and a vehicle missed at confirmation needs a manual void-and-replace or a note, which is the same correction path as every other charge. Blocking confirmation on unresolved registrations favors correct data over a best-effort run, and staff can always deregister the offender. Without a database foreign key, the occupancy rule is enforced by service code and covered by integration tests rather than by PostgreSQL alone.
