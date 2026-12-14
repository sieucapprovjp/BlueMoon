# Use Case Model

## Status

This model is derived from [`prd.md`](prd.md), last reviewed on 2026-12-14. It includes staff account provisioning (ADR-004 through ADR-006), resident household-representative access (ADR-015), the approved v2.0 parking and utility scope (ADR-016 through ADR-018), the accepted v1.0 data relationships and financial rules (ADR-007 and ADR-008), and account/session persistence (ADR-009, ADR-012).

The editable PlantUML source is [`use_case_diagram.puml`](use_case_diagram.puml).

## System Actor

| Actor | Description |
| --- | --- |
| Management Board (`Ban quan tri`) | Authenticated staff responsible for apartment administration, resident and population records, fee collection, search, and statistics |
| Account administrator | Internal actor authorized to issue staff accounts; initial-account bootstrap and other permissions remain to be specified |
| Household representative | Current household head invited by staff; can view only their household, current members, apartment fee information, and household contributions |
| Email delivery service | Supporting system that delivers activation emails; provider remains to be selected |

Other residents, apartment owners, local authorities, and utility/service-charge providers are not application users in this model. The email delivery service is a supporting integration, not a user with management access.

## v1.0 Use Cases

| Area | Use case | Traceability |
| --- | --- | --- |
| Account and access | Issue staff account and email activation instructions (account administrator; email service supports delivery) | US-AUTH-004, FR-AUTH-004, FR-AUTH-007 |
| Account and access | Send replacement activation link for an unactivated account (account administrator; email service supports delivery) | US-AUTH-004, FR-AUTH-009 |
| Account and access | Set password and activate account through emailed link (staff) | US-AUTH-004, FR-AUTH-005 |
| Account and access | Invite current household head and activate the separate resident account | US-RES-002, FR-AUTH-016 |
| Resident portal | View own household, current members, apartment fee information, and household contributions | US-RES-002, FR-AUTH-017 through FR-AUTH-018 |
| Account and access | Log in with email and password | US-AUTH-001, FR-AUTH-001, FR-AUTH-008 |
| Account and access | Manage own personal information | US-AUTH-003, FR-AUTH-003 |
| Account and access | Change password | US-AUTH-002, FR-AUTH-002 |
| Fee collection | Manage fee and contribution information | US-FEE-001 through US-FEE-003, FR-FEE-001 through FR-FEE-006 |
| Fee collection | Record household fee collection | US-PAY-001, FR-PAY-001 through FR-PAY-003 |
| Fee collection | View basic collection statistics | US-STAT-001, FR-STAT-001 through FR-STAT-002 |
| Apartment and population | Manage apartment information | US-APT-001, FR-APT-001 through FR-APT-003 |
| Apartment and population | Manage resident information | US-RES-001, FR-RES-001 and FR-RES-006 |
| Apartment and population | Manage household population information | US-POP-001, FR-RES-002 |
| Apartment and population | Record population changes | US-POP-001, FR-RES-003 |
| Apartment and population | Record temporary absence | US-POP-002, FR-RES-004 |
| Apartment and population | Record temporary residence | US-POP-003, FR-RES-005 |
| Information access | Search and look up management information | US-SEARCH-001, FR-SEARCH-001 through FR-SEARCH-002 |

## v2.0 Use Cases (Approved 2026-12-14)

| Use case | Traceability | Status |
| --- | --- | --- |
| Manage monthly parking fees | US-V2-001, FR-V2-001 through FR-V2-003, FR-V2-005 through FR-V2-007 | Approved for v2.0 (ADR-016) |
| Manage electricity, water, and internet charges | US-V2-002, FR-V2-004, FR-V2-008 | Approved for v2.0 (ADR-017) |

Parking and utility collection reuse the receipt, allocation, reversal, and statistics goals
above (FR-V2-009/010), and the portal goal gains read-only parking and utility views
(FR-V2-011).

## Modeling Decisions

- The diagram shows user goals, not unapproved CRUD operations.
- Login is shown as a standalone use case. Authentication is a precondition for protected management functions rather than an `include` relationship repeated across the diagram.
- Staff registration is represented by administrator-issued accounts under ADR-004. Resident accounts are a separate identity domain under ADR-015: staff invite the current household head, public self-registration is unavailable, and a head transfer invalidates the former head's access until staff invite the new head.
- ADR-006 establishes the initial administrator through an operator-controlled, backend-configured bootstrap against an empty account store. It is deployment behavior rather than a public user goal, so the diagram does not add a public administrator-registration actor or use case. The account administrator's business permissions beyond issuing staff accounts remain TBD.
- v2.0 is visually separated and connected with dashed associations so it cannot be mistaken for v1.0 scope, even though the v2.0 use cases are now approved.
- Mandatory apartment fees shown in the resident portal are informational; liability remains with the apartment owner under ADR-008.
- Approved fee formulas, validation rules, data fields, filters, and statistical metrics remain acceptance details of the existing user goals rather than separate use cases.

## Rendering

Open `use_case_diagram.puml` with a PlantUML-compatible editor or render it with PlantUML:

```text
plantuml docs/product/use_case_diagram.puml
```
