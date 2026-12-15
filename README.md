# BlueMoon

BlueMoon is a web application for the Management Board of the BlueMoon apartment building. It replaces the manual, Excel-based process for apartment information, residents, population changes and fee collection. This repository contains the product documentation, architecture decisions, the API contract, the Spring Boot backend and the React frontend.

## Status

- Version 1.0 is implemented across lanes A–E and accepted as final ([ADR-015](docs/architecture/decisions.md)).
- Version 2.0 (vehicles, parking fees and utility charges, ADR-016 through ADR-018) is implemented and awaiting review; see [`docs/project/tasks.md`](docs/project/tasks.md).
- Automated checks, including browser end-to-end tests, are listed under [Testing](#testing).

## Main Features

- **Accounts and authentication:** administrator-provisioned staff accounts, email activation, JWT sessions with rotating refresh tokens, password change and reset, and separate read-only household-representative accounts.
- **Apartments and people:** apartments with temporal ownership and occupancy, people, households with membership and head history.
- **Temporary records:** temporary absence and temporary residence, plus CSV exports for competent authorities.
- **Fees (v1.0):** effective-dated fee rates, contribution campaigns, monthly billing cycles with mandatory charges, payment receipts with partial and multi-line allocation, and collection statistics.
- **Parking and utilities (v2.0):** vehicle registration, per-vehicle parking rates and monthly parking charges, utility notices from providers (electricity, water, internet), one receipt across all charge families, and a read-only charge view in the resident portal.

The full scope and acceptance criteria are in [`docs/product/prd.md`](docs/product/prd.md).

## Technology Stack

| Layer | Technology |
| --- | --- |
| Backend | Java 17, Spring Boot 3.5, Spring Security with JWT, Spring Data JPA, Flyway, springdoc-openapi |
| Database | PostgreSQL 18 |
| Frontend | React 19, TypeScript, Vite, HeroUI 3 with Tailwind CSS 4, TanStack Query, React Router |
| Contract | OpenAPI 3.1 ([`contracts/openapi.yaml`](contracts/openapi.yaml)) |
| Tooling | Maven Wrapper, npm, Docker and Docker Compose, Playwright, GitHub Actions |

Versions and the upgrade policy are in [`docs/architecture/tech_stack.md`](docs/architecture/tech_stack.md).

## Architecture Overview

```text
React single-page application  ->  Spring Boot REST API  ->  PostgreSQL
```

The two applications are built independently and communicate only through the REST contract. The backend owns business rules, validation, authorization and transactions; the frontend presents the contract. Code is organized by feature in both applications. See [`docs/architecture/architecture.md`](docs/architecture/architecture.md).

## Repository Structure

```text
.
|-- AGENTS.md        Instructions for automated coding agents
|-- backend/         Spring Boot application, Flyway migrations, tests and Dockerfile
|-- frontend/        React application, unit tests, Playwright end-to-end tests and Dockerfile
|-- contracts/       OpenAPI contract and contract tests
|-- docs/            Product, architecture, development and project documentation
|-- scripts/         Backend launchers (run, test, verify) for Windows and macOS/Linux
|-- compose.yaml     Local PostgreSQL 18 and Mailpit; optional `app` profile for both applications
|-- render.yaml      Render Blueprint for the free deployed environment (ADR-021)
|-- .env.example     Environment template (copy to an untracked .env)
`-- .github/         CI workflow and collaboration templates
```

See [`docs/project/project_map.md`](docs/project/project_map.md) for the complete map.

## Prerequisites

- Git
- JDK 17 (the Maven Wrapper downloads Maven; no global Maven needed)
- Node.js 24 LTS and npm (the frontend pins `>=24 <25`; use npm only)
- Docker with Compose v2
- `unzip` on Linux hosts (the Maven Wrapper needs it to verify the Maven download)
- Python 3.12 (only to run the contract tests)

## Quick Start

Run these from the repository root.

1. **Configure the environment.** Copy `.env.example` to an untracked `.env` and set `POSTGRES_PASSWORD` and `SPRING_DATASOURCE_PASSWORD` to the same local-only value. Never commit `.env`. All variables are described in [`docs/development/setup.md`](docs/development/setup.md).
2. **Start the database.** `docker compose up -d --wait` starts PostgreSQL 18 and Mailpit (a local SMTP capture, UI at `http://localhost:8025`). Flyway applies migrations `V1`–`V9` when the backend starts.
3. **Run the backend.**
   - macOS/Linux: `bash scripts/backend.sh run`
   - Windows: `powershell -File scripts/backend.ps1 run`

   `GET http://localhost:8080/health` returns `{"status":"ok"}`. If the JDBC driver rejects your timezone name, see the troubleshooting section of the setup guide.
4. **Create the first administrator.** Set `APP_INITIAL_ADMIN_ENABLED=true` and `APP_INITIAL_ADMIN_EMAIL` in `.env` for the first run, and configure SMTP or Mailpit so the activation link can be delivered ([setup guide](docs/development/setup.md#initial-administrator-bootstrap)). Optionally set `APP_FEE_DEFAULT_RATES_ENABLED=true` on the first run to enter the ADR-014 operating fee rates.
5. **Run the frontend.** From `frontend/`: `npm ci`, then `npm run dev`. The application is served at `http://localhost:5173`.

### Run Everything With Docker

To run the backend and frontend as containers instead of on the host, use the optional `app` profile (after step 1; stop any host backend or frontend first because the ports are shared):

```text
docker compose --profile app up -d --build --wait
```

The frontend is then at `http://localhost:5173` and the backend at `http://localhost:8080`. Emails are captured by Mailpit at `http://localhost:8025`. Stop with `docker compose --profile app down` (add `-v` only to discard the database). Without the profile, Compose starts only PostgreSQL and Mailpit. The images serve local verification and CI, and the backend image is also what the Render deployment builds.

## Deployment

The public demonstration environment is free and defined by [`render.yaml`](render.yaml): a Render Static Site for the frontend, a Render Web Service on the Docker runtime for the backend, and Neon Free PostgreSQL 18 (ADR-021). The setup guide documents the Blueprint steps, the SMTP relay port that free Render services require, the first-administrator bootstrap and the free-tier limits: [`docs/development/setup.md`](docs/development/setup.md#deployment).

## Testing

| Area | Command |
| --- | --- |
| Backend, no database | `bash scripts/backend.sh test` |
| Backend with PostgreSQL (unit, web and `*IT` integration tests, package) | `bash scripts/backend.sh verify` |
| Frontend | From `frontend/`: `npm run lint`, `npm run format:check`, `npm run typecheck`, `npm run test`, `npm run build` |
| Browser end-to-end (Playwright) | Start the stack with `docker compose --profile app up -d --build --wait` (set `APP_INITIAL_ADMIN_ENABLED=true` and `APP_INITIAL_ADMIN_EMAIL=admin@example.com` in `.env` for the first run), then from `frontend/`: `npx playwright install chromium` once and `npm run test:e2e` |
| OpenAPI and contract tests | `python -m pip install -r contracts/requirements-test.txt`, then `python -m unittest discover -s contracts/tests -v` (use a virtual environment) |

Integration tests create their own data, so point `SPRING_DATASOURCE_URL` at a throwaway database and keep `APP_FEE_DEFAULT_RATES_ENABLED=false` while running them. GitHub Actions runs the same checks, including the browser end-to-end job, on every push and pull request. Details are in [`docs/development/testing_strategy.md`](docs/development/testing_strategy.md).

## API Documentation

- The reviewed source of truth is [`contracts/openapi.yaml`](contracts/openapi.yaml); conventions are in [`docs/architecture/api.md`](docs/architecture/api.md) and [`docs/architecture/error_handling.md`](docs/architecture/error_handling.md).
- With `SPRING_PROFILES_ACTIVE=local`, the running backend serves Swagger UI at `http://localhost:8080/swagger-ui/index.html` and generated documentation at `/v3/api-docs`.
- Product APIs require a signed-in account (bearer JWT); only the operations marked public in the contract are anonymous.

## Development Workflow

- Work is contract-first: update `contracts/openapi.yaml`, then the backend, then the frontend, and add tests with each behavior change.
- Database changes go through a new Flyway migration; never edit an applied migration. The next migration number is `V10`.
- Use feature branches and pull requests; do not push to `main`. See [`docs/development/team_workflow.md`](docs/development/team_workflow.md) and [`docs/development/conventions.md`](docs/development/conventions.md).
- Do not commit credentials or `.env` files.
- New team members: run [`docs/development/onboarding_checklist.md`](docs/development/onboarding_checklist.md) to verify a machine end to end.

## Team

Lanes, owners and delivery waves are recorded in [`docs/project/team_plan.md`](docs/project/team_plan.md).

## Documentation Index

- Product: [requirements](docs/product/prd.md), [use cases](docs/product/use_cases.md), [use case diagram](docs/product/use_case_diagram.puml)
- Architecture: [system](docs/architecture/architecture.md), [decisions](docs/architecture/decisions.md), [technology stack](docs/architecture/tech_stack.md), [database schema](docs/architecture/database_schema.md)
- Engineering: [frontend](docs/architecture/frontend.md), [backend](docs/architecture/backend.md), [API](docs/architecture/api.md), [error handling](docs/architecture/error_handling.md)
- Development: [setup](docs/development/setup.md), [conventions](docs/development/conventions.md), [team workflow](docs/development/team_workflow.md), [testing strategy](docs/development/testing_strategy.md), [onboarding checklist](docs/development/onboarding_checklist.md)
- Project: [project map](docs/project/project_map.md), [team plan](docs/project/team_plan.md), [tasks](docs/project/tasks.md), [feature plans and handoffs](docs/project/plans/)
- Agents: [`AGENTS.md`](AGENTS.md)

## License

See [`LICENSE`](LICENSE).
