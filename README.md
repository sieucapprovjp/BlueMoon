# Bluemoon

Bluemoon is an apartment management system project. This repository contains product documentation, architecture decisions, API contracts, backend code, and frontend code.

## Status

- Product scope: v1.0 implemented across lanes A-E (accounts and authentication, apartments with ownership and occupancy, people and households, temporary absence/residence, fee rates, campaigns, billing, receipts, statistics, authority CSV exports); v2.0 parking and utility scope approved on 2026-12-14 (ADR-016 through ADR-018, see the PRD)
- Technology stack: finalized
- Backend: Spring Boot on Java 17 with Flyway `V1`-`V7` on PostgreSQL 18; operations matching `contracts/openapi.yaml`
- Frontend: React 19 + HeroUI 3 with role-guarded screens for every lane
- Release: v1.0 accepted as final ([ADR-015](docs/architecture/decisions.md)); follow-ups and the approved v2.0 plan (ADR-016 through ADR-019) are tracked in [`docs/project/tasks.md`](docs/project/tasks.md)

## Repository

```text
bluemoon/
|-- docs/          Project and engineering documentation
|-- contracts/     Machine-readable API contracts
|-- backend/       Backend application
|-- frontend/      Frontend application
`-- .github/       CI and collaboration templates
```

See [`docs/project/project_map.md`](docs/project/project_map.md) for the complete map.

## Start Here

1. Define the problem, users, scope, and success criteria in [`docs/product/prd.md`](docs/product/prd.md).
2. Review the selected technology stack in [`docs/architecture/tech_stack.md`](docs/architecture/tech_stack.md).
3. Describe the initial system design in [`docs/architecture/architecture.md`](docs/architecture/architecture.md).
4. Follow [`docs/development/setup.md`](docs/development/setup.md) when initializing the applications.
5. Track implementation work in [`docs/project/tasks.md`](docs/project/tasks.md).

## Documentation Index

- Product: [requirements](docs/product/prd.md), [use cases](docs/product/use_cases.md), [use case diagram](docs/product/use_case_diagram.puml)
- Architecture: [system](docs/architecture/architecture.md), [decisions](docs/architecture/decisions.md), [technology stack](docs/architecture/tech_stack.md), [database schema](docs/architecture/database_schema.md)
- Engineering: [frontend](docs/architecture/frontend.md), [backend](docs/architecture/backend.md), [API](docs/architecture/api.md), [error handling](docs/architecture/error_handling.md)
- Development: [setup](docs/development/setup.md), [conventions](docs/development/conventions.md), [team workflow](docs/development/team_workflow.md), [testing strategy](docs/development/testing_strategy.md)
- Project: [project map](docs/project/project_map.md), [team plan](docs/project/team_plan.md), [tasks](docs/project/tasks.md)

## Development

For backend development, install JDK 17 and Docker Compose, then follow [`docs/development/setup.md`](docs/development/setup.md). Copy `.env.example` to an untracked `.env`, configure the local database password, run `docker compose up -d --wait`, and start the backend with `powershell -File scripts/backend.ps1 run` (Windows) or `bash scripts/backend.sh run` (macOS/Linux).

New team members: run [`docs/development/onboarding_checklist.md`](docs/development/onboarding_checklist.md) to verify the full stack on your machine before starting feature work.

`GET http://localhost:8080/health` returns `{"status":"ok"}`. Product APIs require a signed-in account (JWT); enable the initial-administrator bootstrap described in [`docs/development/setup.md`](docs/development/setup.md) to create the first administrator. Lane scope and ownership are described in [`docs/project/team_plan.md`](docs/project/team_plan.md).
