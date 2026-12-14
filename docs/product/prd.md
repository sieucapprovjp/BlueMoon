# Product Requirements Document

## Document Status

| Field | Value |
| --- | --- |
| Product | BlueMoon Apartment Management and Fee Collection System |
| Status | Accepted for v1.0 (ADR-015); v2.0 scope approved 2026-12-14 (ADR-016 through ADR-018) |
| Owner | Project leader (requirement decision-maker) |
| Last reviewed | 2026-12-14 |
| Primary source | Course assignment: BlueMoon apartment fee-management problem statement |

## 1. Product Summary

BlueMoon apartment building currently manages fee collection manually, with some support from Excel. The Management Board needs a web-based system to improve the management of apartment fees, household payments, apartment information, and resident information.

Version 1.0 focuses on fee/contribution management, household fee collection, lookup/search, basic statistics, apartment information, resident information, population changes, temporary absence, temporary residence, authentication, and account self-management for the Management Board.

Version 2.0 is planned to extend fee management with parking fees and utility/service charges collected on behalf of external providers.

## 2. Background And Problem

BlueMoon is a 30-floor apartment building. Residents or apartment owners periodically pay costs used for operation and routine maintenance. Fee-management and collection activities are handled by the elected Management Board.

The current process is manual and uses tools such as Excel, but the Management Board considers the current management effectiveness insufficient. The requested product is therefore a software system for managing apartment fee collection and related resident/apartment information.

## 3. Target Users

| User group | Context | Primary need |
| --- | --- | --- |
| Management Board (`Ban quản trị`) | Staff responsible for apartment administration and fee collection | Manage fees, household payments, apartments, residents, population information, searches, statistics, and their own account |
| Account administrator | Internal account-provisioning responsibility | Issue, disable, and restore staff accounts; use the same v1.0 business-management functions as staff |
| Household representative | Current household head, invited by staff using the email on their resident record | View their own household, current members, apartment fee information, and household contributions |

### 3.1 Non-System Stakeholders

The source mentions local authorities / competent authorities as recipients of resident and population information when requested. The source does **not** state that those authorities directly use the software, so they are not treated as system users in v1.0.

Residents and apartment owners are subjects of managed data and fee collection. The current household head is also a system user through one separate, read-only household-representative account.

## 4. Product Goals

- Replace or reduce manual fee-management work performed with paper records and spreadsheets.
- Manage fee/contribution information centrally.
- Track household fee collection.
- Support lookup, search, and basic collection statistics.
- Maintain basic apartment and resident information needed by the Management Board.
- Maintain population-related information including population changes, temporary absence, and temporary residence.
- Restrict management functions to authenticated Management Board users.
- Give each household's current head a separate, read-only portal for that household's own information.

## 5. Release Scope

### 5.1 Version 1.0 — In Scope

- Internal account provisioning: an initial administrator account, administrator-issued staff accounts, and staff password setup through an activation link sent by email (ADR-004 and ADR-005).
- Login for Management Board users.
- Separate household-representative accounts, invited by staff to the current head's email and activated through a single-use email link.
- A read-only household portal for the current household head to view their household, current members, apartment fee information, and household contribution history.
- Management of the logged-in user's personal information.
- Password change.
- Management of fee/contribution information.
- Collection and tracking of household fees.
- Lookup and search.
- Basic collection statistics.
- Management of apartment information.
- Management of resident information.
- Management of household population information.
- Management of population changes.
- Temporary absence information.
- Temporary residence information.

### 5.2 Version 2.0 — Approved Scope For The v2.0 Release (Out Of v1.0)

Approved 2026-12-14 by the project owner and recorded in ADR-016, ADR-017, and ADR-018. These
items are out of scope for v1.0 and are the approved v2.0 release scope:

- Monthly parking-fee management based on registered resident vehicles.
- Monthly motorcycle parking fee: 70,000 VND/vehicle/month.
- Monthly car parking fee: 1,200,000 VND/vehicle/month (confirmed 2026-12-14).
- Electricity-charge collection on behalf of the service provider, from the provider's notice.
- Water-charge collection on behalf of the service provider, from the provider's notice.
- Internet-charge collection on behalf of the service provider, from the provider's notice.

v2.0 keeps every §5.3 non-goal: no provider integration, no online payment gateway, no mobile
application, no government integration, and no resident self-registration.

### 5.3 Other Non-Goals For v1.0

The source does not request the following, so they must not be assumed as v1.0 requirements without an approved requirement change:

- Resident self-service portal.
- Public self-registration for staff or residents.
- Online payment gateway integration.
- Mobile application.
- Direct integration with government systems.
- Direct integration with electricity, water, or internet providers.
- Features outside the BlueMoon management and fee-collection scope.

## 6. Fee Types And Business Rules

### 6.1 Apartment Service Fee

- Mandatory.
- Collected monthly.
- Used for shared-area cleaning and maintenance, landscaping, waste collection, garden maintenance, security, and similar shared services.
- Calculated based on the owned apartment area.
- The source states a current range of **2,500 to 16,500 VND/m²/month**.

### 6.2 Apartment Management Fee

- Mandatory.
- Collected monthly.
- Used for apartment-management and operation activities.
- Depends on the building/project standard and quality.
- For BlueMoon, the source states the management fee is **from 7,000 VND/m²**.
- The exact rate/configuration rule used by the software is not fully specified and remains to be clarified.

### 6.3 Voluntary Contributions

- Collected in campaigns/periods rather than necessarily every month.
- Coordinated by the Management Board with local authorities or neighborhood organizations.
- Examples include funds for the poor, sea/island funds, charity funds, and similar contributions.
- Not mandatory.
- Payment is voluntary.

### 6.4 Version 2.0 Parking And Utility Rules

- Parking fees are collected monthly based on registered resident vehicles.
- Motorcycle parking fee: **70,000 VND/vehicle/month**.
- Car parking fee: **1,200,000 VND/vehicle/month**, confirmed by the project owner on 2026-12-14. The source wording is `1.200.000 nghìn đồng/xe/một tháng`, which is ambiguous in isolation; the confirmed intent is 1.2 million VND per vehicle per month, not 1.2 billion VND.
- Electricity, water, and internet charges are collected monthly according to notices from the corresponding service providers.

## 7. User Stories

Priority uses `Must`, `Should`, `Could`, and `Won't` relative to the release that contains the
requirement: `v1.0` for §7 rows without a marker, `v2.0` for the rows marked `Must (v2.0)`.

| ID | Story | Priority | Acceptance criteria |
| --- | --- | --- | --- |
| US-AUTH-001 | As a Management Board user, I want to log in so that I can access protected management functions. | Must | A valid Management Board account can authenticate; protected v1.0 management functions are unavailable before successful login. |
| US-AUTH-002 | As a Management Board user, I want to change my password so that I can maintain my account security. | Must | An authenticated user can change the password for their own account. |
| US-AUTH-003 | As a Management Board user, I want to manage my personal information so that my account information remains current. | Must | An authenticated user can view their account email, role, and status and can update their own full name and phone number. They cannot change their own email, role, or status. |
| US-AUTH-004 | As an account administrator, I want to issue internal staff accounts so that Management Board staff can access the system. | Must | The administrator supplies the staff recipient's unique login email. The system emails a single-use activation link valid for 24 hours; staff set their own password to activate the account before normal login. For an unactivated account, the administrator can send a replacement link that invalidates every previous link. No password is sent by email. Public self-registration is unavailable and ordinary staff cannot issue accounts. See section 9.2 for acceptance criteria and section 14 for remaining decisions. |
| US-AUTH-005 | As a Management Board user, I want to reset a forgotten password by email so that I can regain access without administrator help. | Must | An Active user submits their login email and receives a single-use reset link valid for 24 hours, sets a new password satisfying the password policy, and has every existing session revoked. The request never reveals whether the submitted email belongs to an account. (ADR-012) |
| US-FEE-001 | As a Management Board user, I want to manage fee and contribution information so that the system represents the amounts apartments owe and households may voluntarily contribute. | Must | The system maintains effective-dated rates for the two fixed mandatory fee types and lifecycle-managed voluntary campaigns without hard-deleting financial history. |
| US-FEE-002 | As a Management Board user, I want mandatory monthly fees to reflect the source fee rules so that apartment-owner obligations can be determined. | Must | Service and management charges use the apartment area and effective configured rate, remain payable while vacant, and belong to the owner at the first day of the month. |
| US-FEE-003 | As a Management Board user, I want voluntary contributions to remain optional so that households are not treated as obligatorily owing them. | Must | Contribution records can be identified as voluntary and campaign/period-based. |
| US-PAY-001 | As a Management Board user, I want to record fee collection so that I can track what has been paid. | Must | A receipt can partially pay and allocate money across multiple mandatory charges without overpayment. Cash and bank transfer are supported. Confirmed receipts are immutable and mistakes are corrected through reversal. Voluntary contributions use separate single-campaign receipts. |
| US-APT-001 | As a Management Board user, I want to manage apartment information so that apartment data is available for administration and fee calculation. | Must | Each apartment has a unique code, a floor from 1 through 30, a positive area, one owner at a time, and a history of owner and household changes. Records with history are ended or deactivated instead of hard-deleted. |
| US-RES-001 | As a Management Board user, I want to manage resident information so that resident and household population data is available when required. | Must | A person has a required full name and optional gender, phone, email, and citizen identification number. Ownership, household membership, household leadership, occupancy, temporary absence, and temporary residence are represented as separate effective-dated relationships. |
| US-RES-002 | As a household head, I want to view my household and its financial information so that I can see who belongs to my household and understand the apartment's fees and our contributions. | Must | One separate resident account is linked to the current household head. It can view only that household's current members, apartment fee information, and contribution receipts. Mandatory fees are informational; the apartment owner remains liable. |
| US-POP-001 | As a Management Board user, I want to manage household population information and population changes so that current population records can be maintained. | Must | Population changes are derived from the histories of household occupancy, membership, and household leadership rather than duplicated in a separate population-change record. |
| US-POP-002 | As a Management Board user, I want to record temporary absence information so that temporary absence can be tracked. | Must | A temporary-absence record belongs to a current household member and stores its period, destination, reason, actual end, and `REGISTERED`, `ENDED`, or `CANCELLED` lifecycle. |
| US-POP-003 | As a Management Board user, I want to record temporary residence information so that temporary residence can be tracked. | Must | A temporary-residence record belongs to a person, apartment, and receiving household, stores its period, prior location, reason, actual end, and lifecycle, and does not automatically add the person to the household. |
| US-SEARCH-001 | As a Management Board user, I want lookup and search so that I can find relevant management information efficiently. | Must | Search covers people by accent- and case-insensitive contained name plus exact identity/contact fields; apartments by code, floor, current owner, or current household; and financial records by period, lifecycle, and receipt number. |
| US-STAT-001 | As a Management Board user, I want basic fee-collection statistics so that I can understand the current collection status. | Must | The system reports mandatory amounts due, net collected, outstanding, and collection rate by month and fee type, plus net voluntary contributions by campaign and time range. |
| US-V2-001 | As a Management Board user, I want to manage monthly parking fees based on registered vehicles. | Must (v2.0) | A household can register and end motorcycle and car registrations with effective dates; plates are unique while active; each month's parking charges follow the rate valid on the first day, are owed by the apartment owner, are never prorated, and support preview, idempotent confirmation, void, and replacement. |
| US-V2-002 | As a Management Board user, I want to manage electricity, water, and internet charges collected on behalf of providers. | Must (v2.0) | Staff record one provider notice per apartment, utility type, and service month, including meter readings where metered; posting is immediate and idempotent; the derived charge is owed by the apartment owner, supports void and replacement, and appears in collection statistics. |

## 8. Functional Requirements

### 8.1 Authentication And Account

| ID | Requirement | Related story | Status |
| --- | --- | --- | --- |
| FR-AUTH-001 | The system shall require successful login before the Management Board can access the protected apartment, resident, population, fee, payment, search, statistics, and account-management functions. | US-AUTH-001 | Accepted (ADR-004, ADR-009, ADR-012) |
| FR-AUTH-002 | The system shall allow an authenticated Management Board user to change their password. | US-AUTH-002 | Accepted (ADR-004, ADR-009, ADR-012) |
| FR-AUTH-003 | The system shall allow an authenticated Management Board user to manage the personal information stored for their own account. | US-AUTH-003 | Accepted (ADR-004, ADR-009, ADR-012) |
| FR-AUTH-004 | The system shall implement account registration as internal staff-account provisioning by the one account administrator. Public self-registration, additional administrator grants, and account issuance by ordinary staff shall be unavailable. | US-AUTH-004 | Accepted (ADR-004, ADR-009, ADR-012) |
| FR-AUTH-005 | Staff shall activate an issued account by setting their own password through a single-use link sent by email and valid for 24 hours from issuance. Normal login shall remain unavailable until activation succeeds. | US-AUTH-004 | Accepted (ADR-005, ADR-012) |
| FR-AUTH-006 | When explicitly enabled through backend runtime configuration and the account store is empty, the system shall create exactly one initial account administrator in pending-activation state using the configured email, then send the normal 24-hour activation link. It shall not create or reset an account when any account already exists, and no bootstrap password shall exist in code, migration, or configuration. | US-AUTH-004 | Accepted (ADR-006) |
| FR-AUTH-007 | When an administrator issues a staff account, the system shall send account-access instructions and the activation link to the staff email supplied by the administrator. The email shall not contain a password. | US-AUTH-004 | Accepted (ADR-005, ADR-012) |
| FR-AUTH-008 | A staff email shall be trimmed, lowercased, used as the login identifier, and identify at most one account. | US-AUTH-001, US-AUTH-004 | Accepted (ADR-005, ADR-009) |
| FR-AUTH-009 | An account administrator shall be able to send a replacement activation link for an unactivated account. Issuing the replacement shall invalidate every prior activation link for that account, and the replacement shall be valid for 24 hours from its issuance. | US-AUTH-004 | Accepted (ADR-005, ADR-012) |
| FR-AUTH-010 | Accounts shall use the fixed roles `ACCOUNT_ADMIN` and `STAFF`. Exactly one bootstrap-created `ACCOUNT_ADMIN` may exist; it may issue `STAFF` accounts, and staff cannot issue accounts. | US-AUTH-004 | Accepted (ADR-009) |
| FR-AUTH-011 | An account shall store an independently managed full name and optional phone number. An authenticated user may update those fields but not their own login email, role, or status. Account records shall not depend on resident/person records. | US-AUTH-003 | Accepted (ADR-009) |
| FR-AUTH-012 | The account administrator shall be able to disable and restore a staff account. Disabling shall deny further login and revoke its refresh sessions; each disable/restore action shall retain its actor, time, and reason. | US-AUTH-004 | Accepted (ADR-009) |
| FR-AUTH-013 | Authentication shall use short-lived access tokens and hashed, rotating refresh sessions. Raw refresh tokens shall not be persisted. A password change shall revoke every refresh session other than the replacement/current session. | US-AUTH-001, US-AUTH-002 | Accepted (ADR-009, ADR-012) |
| FR-AUTH-014 | `ACCOUNT_ADMIN` and `STAFF` shall access the approved v1.0 apartment, population, fee, collection, search, and statistics functions. Only `ACCOUNT_ADMIN` shall issue, disable, or restore staff accounts. | US-AUTH-001, US-AUTH-004 | Accepted (ADR-009) |
| FR-AUTH-015 | The system shall let a user request a password reset by submitting their login email and shall set the new password through a single-use link valid for 24 hours. Reset requests shall respond identically whether or not the email belongs to an account, shall apply the ADR-012 password policy, shall apply only to Active accounts, and shall revoke every refresh session of the account on success. | US-AUTH-005 | Accepted (ADR-012) |
| FR-AUTH-016 | Household-representative accounts shall be stored and authenticated separately from Management Board staff accounts. Staff invite the current household head using the normalized email on that person's record; public resident self-registration is unavailable. Each household may have at most one resident account, activated by a single-use email link valid for 24 hours. | US-RES-002 | Accepted (ADR-019) |
| FR-AUTH-017 | A resident account shall be bound to the current household-head term and may access resident-portal operations only while that same person remains the current head. A head transfer immediately invalidates the former representative's access; staff must invite the new head, who activates the replacement account. | US-RES-002 | Accepted (ADR-019) |
| FR-AUTH-018 | A resident account shall have read-only access to its own household's current member names, apartment fee information for the household's occupancy periods, and non-reversed contribution receipts for those periods. It shall not access other households, staff-management operations, or staff APIs. Mandatory apartment fees remain the owner's liability and are displayed only as information. | US-RES-002 | Accepted (ADR-019) |

### 8.2 Fee And Contribution Management

| ID | Requirement | Related story | Status |
| --- | --- | --- | --- |
| FR-FEE-001 | The system shall manage the fixed mandatory types `SERVICE_FEE` and `MANAGEMENT_FEE` plus voluntary contribution campaigns. Administrators shall not create another mandatory fee type in v1.0. | US-FEE-001 | Accepted (ADR-008) |
| FR-FEE-002 | Mandatory monthly service and management charges shall equal the apartment-area snapshot multiplied by the effective rate snapshot and rounded to the nearest whole VND using `HALF_UP`. | US-FEE-002 | Accepted (ADR-008) |
| FR-FEE-003 | Each mandatory fee type shall have effective-dated, non-overlapping VND/m²/month rates. Service rates shall be within 2,500–16,500 VND/m²/month and management rates shall be at least 7,000 VND/m²/month. No rate is seeded by a migration; the approved initial rates are entered by an opt-in setting (ADR-014). | US-FEE-002 | Accepted (ADR-008, ADR-014) |
| FR-FEE-004 | An authorized user shall preview and then transactionally confirm a monthly billing cycle with a due date. Repeating confirmation for the same month shall not duplicate charges. | US-FEE-001, US-FEE-002 | Accepted (ADR-008) |
| FR-FEE-005 | Each apartment shall receive one active charge per mandatory fee type and month, including vacant apartments. The owner at the first day of the month shall be the debtor for the entire month; no daily proration shall occur. | US-FEE-002 | Accepted (ADR-008) |
| FR-FEE-006 | A mandatory charge shall preserve the apartment, debtor, area, rate, fee type, amount, and billing-period snapshots used to create it. A charge may be voided only after every receipt allocation against it has been reversed, and a replacement shall retain a link to the voided charge. | US-FEE-001, US-FEE-002 | Accepted (ADR-008) |
| FR-FEE-007 | A voluntary campaign shall have a name, description, date range, lifecycle, and optional target and suggested amounts. It shall not generate household debt. | US-FEE-003 | Accepted (ADR-008) |

### 8.3 Household Fee Collection

| ID | Requirement | Related story | Status |
| --- | --- | --- | --- |
| FR-PAY-001 | A mandatory-fee receipt shall use cash or bank transfer, identify the collecting account, preserve the payer name, and optionally link the payer to a person record. | US-PAY-001 | Accepted (ADR-008) |
| FR-PAY-002 | One mandatory-fee receipt may allocate positive amounts to multiple charges, and a charge may be paid through multiple receipts. Partial payment is allowed; allocation totals shall not exceed either the receipt total or a charge's outstanding amount. | US-PAY-001 | Accepted (ADR-008) |
| FR-PAY-003 | Confirmed receipts and allocations shall be immutable. An input mistake shall be corrected by a separate one-time reversal that retains the original receipt, actor, time, and reason. | US-PAY-001 | Accepted (ADR-008) |
| FR-PAY-004 | Voluntary contributions shall use receipts separate from mandatory-fee receipts. Each contribution receipt shall identify one campaign and the household occupying the apartment at payment time. | US-FEE-003, US-PAY-001 | Accepted (ADR-008) |
| FR-PAY-005 | v1.0 shall not support overpayment, refund, hard deletion of a financial record, or combining mandatory fees and contributions on one receipt. | US-PAY-001 | Accepted (ADR-008) |

### 8.4 Apartment Management

| ID | Requirement | Related story | Status |
| --- | --- | --- | --- |
| FR-APT-001 | Each BlueMoon apartment shall have a unique code, a floor from 1 through 30, and a positive area. Occupancy/vacancy shall be derived rather than stored as an independent mutable status. | US-APT-001 | Accepted (ADR-007) |
| FR-APT-002 | Each apartment shall have exactly one owner at a time, and a person shall own at most one apartment at a time. Owner history shall be retained; ownership does not imply residence. | US-APT-001, US-FEE-002 | Accepted (ADR-007) |
| FR-APT-003 | An apartment may be owner-occupied, occupied by one tenant household, or vacant. One apartment and one household shall each participate in at most one active occupancy relationship at a time. | US-APT-001, US-POP-001 | Accepted (ADR-007) |
| FR-APT-004 | Apartment, ownership, occupancy, and referenced history shall not be hard-deleted. Corrections shall close, void, or replace records according to their lifecycle. | US-APT-001 | Accepted (ADR-007) |

### 8.5 Resident And Population Management

| ID | Requirement | Related story | Status |
| --- | --- | --- | --- |
| FR-RES-001 | A person shall have a required full name and optional gender, phone, normalized email, and unique-when-present CCCD. A current apartment owner or household head shall have both email and CCCD. | US-RES-001 | Accepted (ADR-007) |
| FR-RES-002 | A household shall exist independently from an apartment. Household membership shall retain effective-dated history, and a person shall belong to at most one household at a time. | US-POP-001 | Accepted (ADR-007) |
| FR-RES-003 | Each active household shall have exactly one current head who is a current household member. Household-head history shall be retained; member relationship labels such as spouse or child shall not be stored in v1.0. | US-POP-001 | Accepted (ADR-007) |
| FR-RES-004 | Population changes shall be derived from effective-dated household occupancy, membership, and head histories; the system shall not maintain a duplicate generic population-change entity. | US-POP-001 | Accepted (ADR-007) |
| FR-RES-005 | A temporary absence shall belong to a current household member and retain its registered period, actual end, destination, reason, and `REGISTERED`, `ENDED`, or `CANCELLED` lifecycle. | US-POP-002 | Accepted (ADR-007) |
| FR-RES-006 | A temporary residence shall belong to a person, apartment, and receiving household, retain its registered period, actual end, previous location, reason, and lifecycle, and shall not automatically create household membership. | US-POP-003 | Accepted (ADR-007) |
| FR-RES-007 | The system shall allow the Management Board to retrieve resident/population information when it is needed for provision to competent authorities. | US-RES-001, US-SEARCH-001 | Accepted (ADR-013) |

### 8.6 Search And Statistics

| ID | Requirement | Related story | Status |
| --- | --- | --- | --- |
| FR-SEARCH-001 | People shall be searchable by accent- and case-insensitive contained full name and by CCCD, email, or phone. | US-SEARCH-001 | Accepted (ADR-007) |
| FR-SEARCH-002 | Apartments shall be searchable/filterable by code, floor, current owner, and current household. Charges and receipts shall be filterable by billing/payment period, fee type, lifecycle/derived payment state, and receipt number. Paginated operations shall follow the shared API conventions. | US-SEARCH-001 | Accepted (ADR-007, ADR-008) |
| FR-STAT-001 | Mandatory-fee statistics shall report amount due, net collected, outstanding, and collection rate grouped by month and fee type. Reversed receipts shall not contribute to net collection. | US-STAT-001 | Accepted (ADR-008) |
| FR-STAT-002 | Contribution statistics shall report net collected amounts grouped by campaign and requested time range. v1.0 shall calculate these metrics from transactional records rather than persistent summary tables. | US-STAT-001 | Accepted (ADR-008) |

### 8.7 Version 2.0 Requirements

Approved for the v2.0 release on 2026-12-14 (ADR-016, ADR-017, ADR-018). They are not v1.0
requirements.

| ID | Requirement | Related story | Status |
| --- | --- | --- | --- |
| FR-V2-001 | The system shall manage monthly parking fees based on registered resident vehicles. | US-V2-001 | Approved for v2.0 |
| FR-V2-002 | The motorcycle parking fee rate shall be 70,000 VND/vehicle/month. | US-V2-001 | Approved for v2.0 |
| FR-V2-003 | The car parking fee rate shall be 1,200,000 VND/vehicle/month, the confirmed reading of the ambiguous source wording. | US-V2-001 | Approved for v2.0 |
| FR-V2-004 | The system shall manage monthly electricity, water, and internet charges according to notices from the respective providers. | US-V2-002 | Approved for v2.0 |
| FR-V2-005 | A household shall register and end motorcycles and cars with effective dates. A plate number is normalized and unique system-wide while a registration is open; vehicle types are motorcycle and car; a household may register several vehicles; no hard delete is allowed. | US-V2-001 | Approved for v2.0 |
| FR-V2-006 | Parking rates shall be effective-dated per fee code, non-overlapping, unseeded, and never deleted or silently rewritten once a charge references them. | US-V2-001 | Approved for v2.0 |
| FR-V2-007 | A monthly parking charge shall snapshot the apartment, its owner on the first day of the month, the vehicle registration, the rate, and the amount; the owner is liable; a vehicle active on the first day is billed for the full month with no proration; preview is not persisted, and confirmation is idempotent per month and requires an already-confirmed mandatory billing cycle for that month. An explicit atomic replacement operation shall void an unallocated charge and create a linked replacement; retries shall be idempotent. | US-V2-001 | Approved for v2.0 |
| FR-V2-008 | A utility notice shall be recorded per apartment, utility type, service month, and provider, with meter readings where the utility is metered. Only one notice for that key may be active. Posting shall create one owner-liable charge immediately and idempotently, with an amount equal to the notice, independent of billing-cycle confirmation. Corrections shall void and replace rather than edit; replacement is idempotent on its predecessor. | US-V2-002 | Approved for v2.0 |
| FR-V2-009 | One payment receipt may allocate across mandatory, parking, and utility charges. Contribution receipts stay separate and shall never share a receipt with those families. | US-V2-001, US-V2-002, FR-PAY-005 | Approved for v2.0 |
| FR-V2-010 | Statistics shall report parking and utility amounts due, net collected, outstanding, and collection rate by month and type, computed from transactional records and excluding reversed receipts. | US-STAT-001, US-V2-001, US-V2-002 | Approved for v2.0 |
| FR-V2-011 | The household-representative portal shall show that household's parking and utility charges read-only, labelled informational, without implying household liability. | US-RES-002, FR-AUTH-017 | Approved for v2.0 |

## 9. Primary Business Flows

The assignment explicitly identifies these business flows:

1. Account registration, interpreted as administrator-issued internal staff accounts under ADR-004.
2. Create a fee/collection item.
3. Collect fees.
4. View statistics for contributions/collections.

ADR-007 through ADR-009 define the approved data relationships, billing/collection rules, and account persistence direction. Endpoint shapes and screen-level interaction flows remain to be specified before implementation.

### 9.1 Internal Account Provisioning — Accepted Direction

The requirement decision-maker selected internal provisioning on 2026-09-29 and email activation on 2026-09-30:

1. On initial deployment, an operator explicitly enables bootstrap and supplies the initial administrator email through backend runtime configuration. If the account store is empty, the backend creates exactly one pending `ACCOUNT_ADMIN` account and sends the normal 24-hour activation email. It creates no password. Later startups do not create, replace, reset, or elevate any account when an account already exists.
2. The administrator logs in and issues an account for a Management Board staff member, supplying a unique email address that becomes the account's login identifier. The account awaits activation.
3. The system sends an email containing account-access instructions and a single-use activation link valid for 24 hours. It does not generate or email a temporary password for this flow.
4. The staff member opens the link and submits their chosen password. A successful submission activates the account and consumes the link; merely opening the link does not activate the account or consume it.
5. The staff member logs in and accesses the management functions permitted for that account.

For an unactivated account, the administrator may send a replacement activation email. The replacement link receives a new 24-hour validity period and invalidates every previous activation link for that account.

This resolves who creates accounts, the initial-administrator bootstrap, the login identifier, how staff receive activation instructions, link lifetime, and replacement-link behavior. ADR-009 additionally fixes email canonicalization, account profile fields, the two roles, disable/restore behavior, and hashed rotating refresh sessions. Password policy, token lifetimes, password recovery, email failure handling/provider, and API shapes remain to be specified. No additional account administrator may be created in v1.0.

### 9.2 Email Activation Acceptance Criteria

- An account administrator can issue a staff account with a unique recipient email that becomes the login identifier; an ordinary staff member or unauthenticated caller cannot issue accounts.
- An email already assigned to an account cannot be used to issue another account.
- The recipient receives an email containing account-access instructions and an activation link, with no temporary or chosen password in the message.
- A newly issued account cannot log in normally or access protected management functions until password setup and activation succeed. Sending or opening the email alone does not grant access.
- A valid, unused link allows password setup without an existing login session for 24 hours from issuance. After successful submission, the staff member can log in with their email and chosen password.
- Opening the link alone does not consume it. An invalid, expired, or already-used link cannot activate an account or set/change its password; the page explains that activation cannot proceed.
- Activation links allow one successful password setup only, including concurrent submission attempts.
- An account administrator can send a replacement activation link only while the account remains unactivated. Once the replacement is issued, every older link fails and the replacement expires 24 hours after its own issuance.
- An email-send failure does not activate the account. Provider acceptance of a message is not proof of inbox delivery. Per ADR-012 the issuing/bootstrap operation reports the send outcome (sent/failed), the failure is logged without credentials or raw tokens, and recovery uses a replacement activation link or, for the initial administrator, the operator recovery command.

Implementation verification must cover these cases through the real frontend/backend flow and include a controlled email-delivery check. It must include the 24-hour boundary, canonicalized duplicate email, replacement-link invalidation, invalid/used links, concurrent activation, and pending-account access denial. Per ADR-012 it must also cover the password-policy boundaries (fewer than 8 characters, or missing an uppercase letter, a lowercase letter, or a digit, rejected at activation, password change, and password reset), a post-commit send failure that leaves the account pending with a valid link and is recovered through a replacement link or the operator recovery command, and the reset flow: expired or already-used reset links are rejected, reset responses never reveal whether the email belongs to an account, a successful reset revokes every existing session, and reset requests for pending or disabled accounts send no email.

### 9.3 Initial Administrator Bootstrap Acceptance Criteria

- Bootstrap is disabled by default and requires an explicit backend-only runtime setting plus an initial administrator email.
- With bootstrap enabled and an empty account store, concurrent application starts result in exactly one pending `ACCOUNT_ADMIN` account for the configured email and one effective activation token.
- The initial administrator uses the same email activation behavior defined in section 9.2. No plaintext or temporary password is stored in source control, a Flyway migration, configuration, logs, or email.
- If any account already exists, startup never creates another bootstrap administrator, changes an email or role, resets a password, or issues a new activation link automatically.
- Leaving bootstrap configuration present after successful initialization cannot modify an existing account. Operators should still remove or disable it after the initial account is created.
- A pending initial administrator cannot use protected functions until activation succeeds.
- Recovery for an expired link or email-send failure is an explicit operator action available only while no activated account administrator exists. It rotates the activation token and sends a replacement email; it is not exposed as a public HTTP endpoint. The exact operator command will be specified with the implementation and deployment environment.
- Logs may report bootstrap state and the target email but must not contain raw activation tokens, passwords, or mail-provider credentials.

### 9.4 Monthly Mandatory Billing Acceptance Criteria

- An authorized user can preview a month before confirmation. Preview does not persist charges.
- Confirmation requires an approved effective rate for both fixed fee types and a due date, creates the billing cycle and all charges atomically, and is idempotent for the same month.
- Every non-retired apartment receives one service-fee charge and one management-fee charge, even when it is vacant.
- Each charge snapshots the apartment area, effective rate, owner on the first calendar day of the month, and rounded whole-VND amount. Later apartment, owner, or rate changes do not rewrite it.
- A mid-month owner change does not prorate or transfer that month's charges.
- A charge with any effective receipt allocation cannot be voided. After every related receipt is reversed, it may be voided and replaced once without deleting the original.

### 9.5 Collection Acceptance Criteria

- A mandatory-fee receipt has a unique number, positive amount, collection date/time, cash or bank-transfer method, payer-name snapshot, optional payer-person link, and collecting account.
- One receipt can allocate to multiple charges and multiple receipts can partially pay one charge. The transaction rejects a receipt whose allocation lines do not equal the receipt total or would make any charge overpaid.
- A confirmed receipt and its allocations cannot be edited or deleted. One reversal record, with actor, time, and reason, removes its amount from net collection and reopens the affected balances.
- A contribution receipt is separate, belongs to one active campaign and the household occupying its apartment at payment time, and creates no amount due.
- Refunds, overpayments, and mixed mandatory/contribution receipts are unavailable in v1.0.

### 9.6 Household Representative Portal

- Staff invite the current household head using the normalized email on the head's resident record. The resident account is separate from all staff accounts; residents cannot self-register.
- Each household has at most one resident account. A single-use activation link valid for 24 hours lets the current head set a password. Reissuing an invitation invalidates all prior links.
- The account is bound to the exact current household-head term. As soon as headship changes, the former head's access and refresh capability fail. Staff must invite the new head, who activates the replacement account.
- The portal is read-only and shows only the representative's own household, current member names, apartment fee information for the household's occupancy periods, and non-reversed contributions for those periods. It does not expose CCCD, phone, email, staff operations, or another household's data.
- Mandatory apartment charges are shown as informational records only. The apartment owner at the start of the billing month remains responsible for them; the portal does not assert that the resident household owes the amount.
- Portal finance data is derived from existing charges, allocations, occupancy, and contribution receipts. A receipt linked to a different household or apartment must not appear.

### 9.7 Parking Billing And Collection (v2.0)

1. Staff register a motorcycle or car for a household with an effective start date. The system requires a normalized plate unique among open registrations and a household occupancy covering the period.
2. Staff preview the parking charges for a month. The preview is computed only: it lists each active registration with its apartment, owner on the first day, rate, and amount, plus warnings for registrations whose apartment has no owner.
3. Staff may preview before the mandatory billing cycle is confirmed. Confirmation requires an existing confirmed billing cycle for the month, then creates the month's parking charges atomically and is idempotent per month. Only registrations covering the first day are billed, using the rate valid on that day, and the full month is charged regardless of when the registration started or ended.
4. Each charge is owed by the apartment owner recorded at the first day and is collected through the normal receipt. A charge may be voided without replacement only while it has no non-reversed allocation. An explicit replacement operation atomically voids an unallocated charge and creates a linked replacement for the same month, registration, and fee code, using the rate and owner valid on the first day; retries for that charge are idempotent.
5. Ending a registration closes its period without deleting history and without refunding or reducing the current month's charge.

### 9.8 Utility Notice Collection (v2.0)

1. When a provider notice arrives, staff record the apartment, utility type (`ELECTRICITY`, `WATER`, `INTERNET`), service month, provider, amount, provider reference, and meter readings where the utility is metered.
2. Posting creates exactly one owner-liable utility charge immediately, for exactly the notice amount. Repeating the same request for an active apartment/type/service-month/provider key is idempotent; a different payload for that key is a conflict and must use the replacement flow.
3. Only one notice for that key may be active. A correction atomically voids the notice and its unallocated charge, then creates a replacement notice/charge pair linked to the prior pair. Repeating the replacement with the same payload is idempotent on its predecessor; a different payload conflicts. A notice whose charge has a non-reversed allocation cannot be voided or replaced. A charge cannot be voided independently of its notice.
4. Voiding a notice without replacement also voids its unallocated charge. A replacement after a void must use the explicit replacement operation; it cannot be posted as a new unrelated notice with the same key.
5. A utility charge is collected through the normal receipt, may share a receipt with mandatory and parking charges, and is excluded from net collected amounts when its receipt is reversed.
6. Statistics report utility amounts due, net collected, outstanding, and collection rate by service month and type. The resident portal shows the household's utility charges read-only and informationally.

### 9.9 Version 2.0 Business Rules, Acceptance Criteria, And Exceptions

Mechanics beyond ADR-016 through ADR-018 are specified in ADR-020. Every criterion below is
verified by at least one automated test named in [`tasks.md`](../project/tasks.md).

**Business rules**

| ID | Rule |
| --- | --- |
| BR-V2-01 | A plate is trimmed, uppercased, stripped of whitespace, `-` and `.`, and must then match `[0-9A-Z]{4,12}`. One vehicle exists per normalized plate. |
| BR-V2-02 | A vehicle has at most one registration covering any date. A registration needs an open household with an occupancy covering its start date. A household has no vehicle cap. |
| BR-V2-03 | A registration is billable for a month when it covers the first day of that month. Registering after the first day, or ending on or before the next first day, never prorates, refunds, or reduces a month. |
| BR-V2-04 | The parking amount equals the `vehicle_fee_rate` valid on the first day of the month for the vehicle's fee code (`MOTORCYCLE_PARKING` or `CAR_PARKING`). Rates are configured data: 70,000 VND (motorcycle) and 1,200,000 VND (car, confirmed 2026-12-14) are entered through the rate screen and are never hardcoded or seeded. |
| BR-V2-05 | A parking charge is owed by the apartment owner on the first day of the month; the registrant household is shown for reference only. |
| BR-V2-06 | Parking confirmation requires the month's mandatory billing cycle to exist, never creates one, and is idempotent per month. |
| BR-V2-07 | A utility notice is unique per apartment, utility type, service month, and provider (case-insensitive). It creates exactly one charge owed by the apartment owner on the posting date, independent of billing-cycle confirmation. |
| BR-V2-08 | Meter readings are optional, both-or-neither, non-decreasing, and allowed only for `ELECTRICITY` and `WATER`. They never change the notice amount. |
| BR-V2-09 | Parking and utility charges are corrected only by void plus replacement. A charge with a non-reversed allocation cannot be voided. |
| BR-V2-10 | A receipt may allocate to mandatory, parking, and utility charges together, never to contribution campaigns. Allocations never exceed a charge's outstanding amount. |
| BR-V2-11 | Statistics and portal values are computed from transactional records; voided charges and reversed receipts contribute nothing. |

**Acceptance criteria**

| ID | Requirement | Criterion (verifiable) |
| --- | --- | --- |
| AC-V2-01 | FR-V2-005 | `POST /vehicles` with plate `59a1-123.45`, type `MOTORCYCLE`, an open household and a start date inside its occupancy returns `201`, plate `59A112345`, and an open registration. |
| AC-V2-02 | FR-V2-005 | Registering a plate that already has a registration overlapping the requested period, for the same or another household, returns `409 VEHICLE_ALREADY_REGISTERED`. After the registration ends, another household can register the same plate from the end date. |
| AC-V2-03 | FR-V2-005 | A household without an occupancy covering `startDate`, or a closed household, returns `422 VALIDATION_FAILED` on `householdId` or `startDate`. A household can register two or more vehicles. |
| AC-V2-04 | FR-V2-005 | Deregistering with `endDate` after `startDate` closes the period at that exclusive date, keeps the vehicle readable, and a second deregistration returns `409 VEHICLE_REGISTRATION_ENDED`. |
| AC-V2-05 | FR-V2-005 | Changing a vehicle's type after a parking charge exists returns `409 VEHICLE_TYPE_LOCKED`; changing to a plate used by another vehicle returns `409 VEHICLE_ALREADY_REGISTERED`. |
| AC-V2-06 | FR-V2-005 | `GET /vehicles` filters by `householdId`, `apartmentId`, `vehicleType`, `status` (`ACTIVE` or `ENDED`), `plate` contains, and `activeOn`, with `Page`/`Size`/`Sort` and `422` for an unsupported sort or size. |
| AC-V2-07 | FR-V2-002 | Creating a `MOTORCYCLE_PARKING` rate of 70,000 VND from a month boundary returns `201`; a fresh database has no rate; an overlapping period for the same code returns `409 VEHICLE_FEE_RATE_OVERLAP`; a non-first-of-month date or a non-positive amount returns `422`. |
| AC-V2-08 | FR-V2-003 | The same operation accepts a `CAR_PARKING` rate configured by staff, with no value fixed in code. A month with only motorcycles is previewed and confirmed without any car rate; a month with a billable car and no car rate returns `409 PARKING_RATE_MISSING` naming `CAR_PARKING`. |
| AC-V2-09 | FR-V2-007 | Preview for a month returns each registration covering the first day with apartment, owner, fee code, rate and amount, totals per fee code, and warnings for unresolved registrations, and persists nothing. |
| AC-V2-10 | FR-V2-007 | Confirm for a month creates one active charge per billable registration with amount equal to the rate snapshot; a registration starting on the 2nd is not charged that month; one ending on the 20th is charged the full month. |
| AC-V2-11 | FR-V2-007 | A second confirm for the same month, sequential or concurrent, returns the same charges and creates no duplicate (`201` first, `200` afterwards). Confirm without the month's billing cycle returns `409 BILLING_CYCLE_NOT_CONFIRMED`. |
| AC-V2-12 | FR-V2-007 | Confirm with a billable registration whose apartment has no owner (`APARTMENT_WITHOUT_OWNER`) or whose household has no occupancy (`HOUSEHOLD_WITHOUT_OCCUPANCY`) returns `409` and creates nothing. |
| AC-V2-13 | FR-V2-007 | Voiding a parking charge requires a reason, returns `409 CHARGE_HAS_EFFECTIVE_ALLOCATION` while a non-reversed allocation exists, and succeeds after the receipt is reversed. Replacement creates one active charge linked through `replacesChargeId`; a second replacement returns `409 CHARGE_ALREADY_REPLACED`. |
| AC-V2-14 | FR-V2-004, FR-V2-008 | `POST /utility-notices` for an owned apartment, `ELECTRICITY`, a first-of-month service month, a provider, a positive amount and a due date creates an active notice and exactly one active charge owed by the current owner, even when no billing cycle exists for that month. |
| AC-V2-15 | FR-V2-008 | A second notice for the same apartment, type, month, and provider (differing only in case or surrounding spaces) returns `409 UTILITY_NOTICE_DUPLICATE` and creates no charge; a different provider for the same month succeeds. |
| AC-V2-16 | FR-V2-008 | Invalid input returns `422`: amount not positive, service month not a first day, due date before the service month, readings on `INTERNET`, only one reading, or `readingTo` below `readingFrom`. An ownerless apartment returns `409 APARTMENT_WITHOUT_OWNER`; an unknown or retired apartment returns `422`. |
| AC-V2-17 | FR-V2-008 | Voiding a notice requires a reason, voids its charge, returns `409 CHARGE_HAS_EFFECTIVE_ALLOCATION` while the charge has a non-reversed allocation, and a replacement notice with `replacesNoticeId` links both notice and charge; replacing a non-void or already replaced notice returns `409`. |
| AC-V2-18 | FR-V2-009 | One `POST /payment-receipts` with lines for a mandatory, a parking, and a utility charge, whose sum equals `totalAmount`, returns `201` with each line's `chargeFamily`; every family's paid amount and payment status update. |
| AC-V2-19 | FR-V2-009 | A line with zero or two charge ids returns `422`; a line above the outstanding amount returns `409 ALLOCATION_EXCEEDS_OUTSTANDING`; a voided charge returns `409 CHARGE_NOT_PAYABLE`; a request that only uses `mandatoryChargeId` behaves exactly as in v1.0. |
| AC-V2-20 | FR-V2-009 | Reversing a mixed receipt reopens the outstanding amount of every family and counts nothing in any statistic. |
| AC-V2-21 | FR-V2-010 | `GET /statistics/parking-fees` returns, per month and fee code, `chargeCount`, `amountDue`, `netCollected`, `outstanding`, and `collectionRate`; `GET /statistics/utility-charges` does the same per service month and utility type; voided charges and reversed receipts are excluded. |
| AC-V2-22 | FR-V2-011 | `GET /resident/portal` returns `parkingCharges` and `utilityCharges` only for apartments the household occupied in the charge month, with amounts and settlement status (the portal labels them informational), and never another household's charges. |
| AC-V2-23 | All | Every new operation declares `bearerAuth`; it returns `401` without a token, `403` for a resident token, and works for `ACCOUNT_ADMIN` and `STAFF`. |
| AC-V2-24 | Regression | Every v1.0 operation, contract test, and migration `V1`–`V7` behavior is unchanged; `V8` upgrades a populated `V7` database without data loss. |

**Exceptions and edge cases**

- A household that moves apartment keeps its open registrations; the next month's charge follows the new apartment and its owner.
- A registration whose household has no occupancy on the first day blocks confirmation until staff fix the data or deregister the vehicle.
- Correcting a rate after confirmation requires void and replacement of that month's parking charges; the snapshot is never rewritten.
- A utility notice that arrives after its month's cycle was confirmed is still posted immediately.
- An owner change after posting does not move an existing charge; correction is void and replacement.

**Out of scope for v2.0**

Provider integration or file import, online payment, building-wide utility splitting, proration or refunds, vehicle photos or parking-slot assignment, per-household vehicle caps, resident self-registration of vehicles, resident payment actions, and any fee for vehicle types other than motorcycle and car.

## 10. Non-Functional Requirements

Only requirements supported by the source or accepted project decisions are stated as requirements. Other categories remain TBD instead of being invented.

| ID | Category | Requirement | Verification |
| --- | --- | --- | --- |
| NFR-SEC-001 | Access control | Protected v1.0 management functions shall be accessible only after successful Management Board login. | Attempt protected operations without authentication and verify access is denied. |
| NFR-SEC-002 | Resident data isolation | A household representative shall access only the current household bound to their resident account; a resident token shall never authorize staff APIs. | Test cross-household identifiers, head changes, resident tokens on staff routes, and staff tokens on resident routes. |
| NFR-TECH-001 | Delivery form | The product shall be a web application. | Verify the delivered system is accessible through a web frontend and backend API. |
| NFR-DATA-001 | Persistence | Application data shall use the project-approved centralized PostgreSQL database. | Verify application persistence configuration and integration tests against PostgreSQL. |
| NFR-PERF-001 | Performance | No numeric target for v1.0: the source defines none (ADR-015). Concurrency-sensitive financial writes are serialized by row locks and covered by integration tests. | Revisit if the Management Board sets a target. |
| NFR-ACC-001 | Accessibility | No formal standard for v1.0: the source defines none (ADR-015). The frontend uses HeroUI/React Aria components and `jsx-a11y` linting. | Revisit if a standard is required. |
| NFR-REL-001 | Reliability | No availability or recovery target for v1.0: the source defines none (ADR-015). Operators back up PostgreSQL using their hosting provider's facilities. | Revisit at production hosting. |

## 11. Project Constraints

### 11.1 Constraints From The Assignment

- The system is intended to be delivered as a web application.
- The source originally proposes Java (Spring Boot), ReactJS, and a centralized MySQL Server database.

### 11.2 Accepted Repository Decisions

The repository's accepted architecture decision supersedes the source's MySQL implementation choice while preserving the required product behavior:

- Java 17.
- Spring Boot 3.x.
- React with TypeScript.
- HeroUI for the primary component library.
- PostgreSQL as the relational database.
- REST/OpenAPI for the frontend/backend contract.

Exact versions and tooling belong to `docs/architecture/tech_stack.md` and `docs/architecture/decisions.md`, not this PRD.

## 12. Success Metrics

The source does not define measurable success targets, and v1.0 accepts none (ADR-015). Do not invent them before stakeholder agreement; the metrics below stay unmeasured until the Management Board sets them after first use.

| Metric | Baseline | Target | Measurement method |
| --- | --- | --- | --- |
| Manual/spreadsheet management effort | Current process uses manual records and Excel | TBD | TBD |
| Fee-record accuracy | TBD | TBD | TBD |
| Search/retrieval efficiency | TBD | TBD | TBD |
| Collection-statistics usefulness | TBD | TBD | TBD |

## 13. Risks And Assumptions

| Item | Type | Impact | Response |
| --- | --- | --- | --- |
| “Manage” is not decomposed into exact CRUD operations in the source. | Requirement gap | High | Define allowed operations per resource before coding destructive actions. |
| Email activation and initial-administrator bootstrap required policy decisions before authentication implementation. | Requirement gap | High | Resolved 2026-11-15 by ADR-012 (password policy, token lifetimes, Gmail SMTP delivery, send-failure handling, self-service reset); follow ADR-004 through ADR-006, ADR-009, and ADR-012 and verify email delivery. |
| The approved database model depends on PostgreSQL 18 temporal constraints and required extensions. | Delivery risk | Medium | Keep the implemented Flyway migrations immutable and run clean-schema plus sequential-upgrade integration tests on every change. |
| Search requires Vietnamese accent-insensitive contained-name matching. | Technical risk | Medium | Persist a deterministic normalized search value and use the approved trigram index; verify Vietnamese normalization cases before implementation. |
| Financial correctness depends on transaction-level checks across receipts, allocations, reversals, and charge replacement. | Integrity risk | High | Enforce row-level constraints in PostgreSQL and cross-row invariants in locked backend transactions with integration tests. |
| The v2.0 car parking fee text is ambiguous. | Source ambiguity | Medium | Resolved 2026-12-14: the project owner confirmed 1,200,000 VND/vehicle/month; PRD §6.4 records the confirmed amount. |
| The source uses MySQL while the team has selected PostgreSQL. | Implementation divergence | Low | Treat PostgreSQL as an accepted technical decision; preserve product behavior. |

## 14. Open Questions

Questions 1–5 are answered. Question 5 (the v2.0 car parking fee) was answered on 2026-12-14 as part of the approved v2.0 scope (ADR-016):

1. **Authentication completion — answered 2026-11-15 (ADR-012):** password policy of at least 8 characters with uppercase, lowercase, and digit; access tokens 30 minutes with 30-day sliding refresh sessions; Gmail SMTP with an app password; send-failure recovery through replacement links; and self-service password reset. The remaining API-shape details follow the lane A contract.
2. **API and UI contracts — answered 2026-12-14 (ADR-015):** `contracts/openapi.yaml` (83 operations) is the API contract, and each lane's `frontend/src/features` module is the accepted screen workflow.
3. **Operational data — answered 2026-12-13 (ADR-014):** service fee 5,000 and management fee 7,000 VND/m²/month, effective 2027-01-01, entered by an opt-in first-deployment setting. The schema still seeds neither rate.
4. **Authority export — answered 2026-12-13 (ADR-013):** CSV downloads of the resident roster, temporary absences and temporary residences, capped at 20,000 rows. The [D1 decision packet](../project/plans/temporary-records-d1.md) records the options considered.
5. **v2.0 car fee — answered 2026-12-14 (ADR-016):** the intended monthly car parking fee is 1,200,000 VND/vehicle/month, not 1.2 billion VND; PRD §6.4 records the confirmed amount.

## 15. Requirement Interpretation Rules For Agents

- Do not silently expand the word **“manage”** into create/read/update/delete unless the specific operations have been approved.
- Do not implement v2.0 requirements as part of v1.0 unless the PRD is changed first.
- Do not invent domain fields, payment rules, statistics, permissions, or search behavior to fill requirement gaps.
- When an open question blocks a task, stop and report the missing decision.
- Product behavior changes must update this PRD before or together with implementation.
- API and database designs must trace back to an approved functional requirement in this document.
