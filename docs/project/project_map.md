# Project Map

## Root

| Path | Purpose |
| --- | --- |
| `AGENTS.md` | Instructions for automated coding agents |
| `README.md` | Project entry point and documentation index |
| `.editorconfig` | Shared editor formatting defaults |
| `.env.example` | Safe environment-variable template |
| `docs/product/` | Requirements and use cases |
| `docs/architecture/` | System design, engineering contracts, and decisions |
| `docs/development/` | Setup, conventions, testing, and team workflow |
| `docs/project/` | Project map and active work |
| `contracts/` | Machine-readable service contracts |
| `backend/` | Backend source, tests and `Dockerfile` |
| `frontend/` | Frontend source, unit tests, Playwright end-to-end tests (`e2e/`) and `Dockerfile` |
| `compose.yaml` | Local PostgreSQL 18 service with a persistent volume, Mailpit SMTP capture, and the optional `app` profile that runs both applications |
| `render.yaml` | Render Blueprint for the free deployed environment (frontend static site, backend Docker service); the database is Neon (ADR-021) |
| `scripts/` | Local backend launch, test, and verification commands |
| `.github/` | CI and GitHub collaboration templates |

## Documentation Ownership

| Document | Update when |
| --- | --- |
| `docs/product/prd.md` | Product scope or behavior changes |
| `docs/product/use_cases.md` and `docs/product/use_case_diagram.puml` | Actors, use cases, or release scope changes |
| `docs/architecture/architecture.md` | System boundaries or component interactions change |
| `docs/architecture/tech_stack.md` | A technology is selected, replaced, or upgraded |
| `docs/architecture/frontend.md` | Frontend structure or practices change |
| `docs/architecture/backend.md` | Backend structure or practices change |
| `docs/architecture/api.md` | API-wide conventions change |
| `docs/architecture/database_schema.md` | Persistent data structures change |
| `docs/architecture/error_handling.md` | Error format or privacy rules change |
| `docs/architecture/decisions.md` | A significant decision is accepted or superseded |
| `docs/development/setup.md` | Local setup steps or prerequisites change |
| `docs/development/conventions.md` | Code and naming conventions change |
| `docs/development/testing_strategy.md` | Test scope or verification practices change |
| `docs/development/team_workflow.md` | Feature ownership, shared-file coordination, or review workflow changes |
| `docs/development/onboarding_checklist.md` | Setup verification steps or prerequisites change |
| `docs/project/tasks.md` | Backlog or completed work changes |
| `docs/project/team_plan.md` | Lane assignments, delivery waves, or decision routing change |
| `docs/project/project_map.md` | Repository layout or document ownership changes |

## Dependency Direction

The module boundaries are defined in `docs/architecture/architecture.md`, with paths in `docs/architecture/frontend.md` and `docs/architecture/backend.md`. Frontend and backend communicate through the OpenAPI contract. Backend cross-feature calls go through documented services; frontend features do not import each other's internals. Both applications are implemented for v1.0 and v2.0; lanes and ownership are recorded in `docs/project/team_plan.md`.
