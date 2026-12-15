# Architecture

## Status

The technology architecture, feature-oriented code organization, and the v1.0 and v2.0 data relationships are accepted and implemented. Flyway migrations `V1`–`V9` implement the schema specified in `database_schema.md`, and the backend and frontend implement every operation in `contracts/openapi.yaml`. External utility-provider integrations remain out of scope.

## Context

BlueMoon serves authenticated Management Board staff and household representatives. The browser is untrusted: the backend validates input, enforces authorization, and owns database access. Staff accounts and resident accounts are separate identity domains. A resident account is read-only and limited to the household whose current head was invited. Transactional email for staff and resident activation uses the configured backend mail integration; utility-provider integrations remain outside the approved scope.

ADR-004 establishes internal staff provisioning: an initial account administrator issues staff accounts. ADR-019 separately establishes household-representative accounts: staff invite the current household head using the email on the resident record; the head activates by single-use email link. Each resident account is bound to the current head term and has read-only access to that household's portal. Public self-registration is excluded. Staff and resident authentication use separate account tables and route scopes; resident tokens cannot access staff APIs.

The backend owns activation validation, password setup, and email dispatch through the SMTP integration (ADR-012); the frontend presents the activation form. Mail credentials belong only in backend configuration.

The bootstrap belongs in the account feature, after Flyway has established the approved account schema. It must be idempotent and concurrency-safe through database constraints and a transaction. It is not a Flyway data seed and exposes no public bootstrap endpoint. A successful database commit triggers email dispatch without logging the raw activation token. Explicit operator recovery may rotate the pending initial administrator's activation token only while no activated account administrator exists.

## Module Boundaries

- The five-person team owns work by feature across both applications, contracts, migrations, and tests.
- Backend code is grouped by feature under `vn.bluemoon`; each feature contains only the controller, DTO, service, repository, and entity classes it needs.
- Frontend code is grouped under `src/features/<feature>`, with shared bootstrapping in `app`, layout in `layouts`, UI in `components`, and API infrastructure in `lib/api`.
- Backend services may call another feature's documented service interface. Do not access another feature's repository directly or introduce cyclic service dependencies. Entity relationships across features require agreement in the database schema first.
- Frontend features do not import another feature's internal pages, components, or API implementation. Shared contracts belong in agreed public types; reusable technical code belongs in shared folders.
- Do not create generic CRUD base controllers/services or empty business modules in advance.

See [`backend.md`](backend.md), [`frontend.md`](frontend.md), and [`team_workflow.md`](../development/team_workflow.md) for paths and coordination rules.

## System Shape

```text
User
  |
React single-page application
  |
Spring Boot REST API
  |
PostgreSQL
```

The frontend and backend are independently built applications. They communicate through the REST contract in `contracts/openapi.yaml`.

## Components

| Component | Responsibility | Owns data |
| --- | --- | --- |
| React frontend | User interface, routing, client validation, and server-state presentation | Browser-local UI state only |
| Spring Boot backend | Business rules, validation, security, transactions, and REST API | Application behavior |
| PostgreSQL | Durable relational data | Application records |
| Flyway | Versioned database migrations | Schema history |

## Data Flow

The backend implements every feature operation in `contracts/openapi.yaml` behind JWT authentication; any route not listed there stays denied by default, and the frontend consumes the same contract.

1. React Router selects the client view.
2. TanStack Query coordinates server state and calls the API through Axios.
3. Spring Security authenticates JWT bearer tokens through JJWT 0.13.0 and authorizes requests.
4. Spring Web validates and delegates requests to application services.
5. Spring Data JPA reads or writes PostgreSQL within backend-managed transactions.
6. The API returns JSON matching the OpenAPI contract.

Token issuance, refresh, revocation, and storage rules follow ADR-012 and are described in [`api.md`](api.md) and [`backend.md`](backend.md).

## Quality Attributes

- Security: Spring Security with JWT and hashed rotating refresh sessions; token lifetimes, password policy and recovery follow ADR-012; a detailed threat model is not yet written
- Availability: to be defined
- Performance: to be defined
- Scalability: to be defined
- Observability: application logging is required; metrics and tracing are to be defined

## Deployment

Docker Compose runs PostgreSQL 18 and a Mailpit SMTP capture for local development. Its optional `app` profile also builds and runs both applications from their Dockerfiles for local verification and the CI end-to-end job (ADR-020).

Production deployment is the free demonstration environment defined by the repository-root [`render.yaml`](../../render.yaml) Blueprint (ADR-021):

- The React application is deployed as a Render Static Site, with a `/*` rewrite to `index.html` for client-side routes and `VITE_API_ORIGIN` baked in at build time.
- The Spring Boot application is deployed as a Render Web Service on the Docker runtime, built from `backend/Dockerfile`, with `/health` as the health check.
- Persistent data is hosted on Neon Free PostgreSQL 18, reached over TLS with the direct (non-pooler) endpoint so Flyway can migrate. Render's own free PostgreSQL expires after 30 days, so it is not used for the deployed environment.
- Neon and SMTP credentials are entered in Render; `APP_AUTH_JWT_SECRET` is generated there. Nothing secret is tracked in the repository.

## Architecture Decisions

Record durable decisions in [`decisions.md`](decisions.md), including alternatives and consequences.
