# Setup

## Current State

The backend, the frontend and the Compose services (PostgreSQL 18 and Mailpit) are initialized, and every command below is executable. Authentication and the apartment, person, household, temporary-record, fee, billing, vehicle, parking and utility slices are implemented; sign-in needs an activated account, so enable the initial-administrator bootstrap below and see the email-delivery note.

## Repository Setup

1. Clone the repository: `git clone https://github.com/sieucapprovjp/BlueMoon.git`.
2. Create a local environment file from `.env.example`.
3. Do not place real secrets in tracked files.
4. Review `docs/product/prd.md`, `docs/architecture/tech_stack.md`, and `docs/project/tasks.md` before starting implementation.

## Prerequisites

| Tool | Version | Required |
| --- | --- | --- |
| Git | Current supported version | Yes |
| JDK | 17 | For backend development |
| Maven | 3.9.11, downloaded by Maven Wrapper 3.3.4 | No global Maven installation needed |
| Node.js | 24 LTS | For frontend development |
| npm | Supplied with the approved Node.js release | For frontend dependencies and scripts |
| Docker with Compose v2 | Current supported version | For local services and the optional containerized stack |
| `unzip` | Any (Linux hosts) | The Maven Wrapper downloads the Maven `.zip`; see Troubleshooting |
| PostgreSQL | 18 | Through Docker Compose |

## Environment Variables

The root `.env.example` defines the local environment. Copy it to an untracked root `.env` and fill the two password values with the same local-only value. Use plain, unquoted `KEY=value` lines; launch scripts do not interpret shell substitutions, quotes, or multiline values. A locally generated alphanumeric password avoids Compose interpolation differences. Update both this document and the template whenever configuration changes.

| Variable | Local value / rule | Consumer |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `local` | Backend profile |
| `SERVER_PORT` | `8080`; valid TCP port | Backend HTTP server |
| `FRONTEND_ORIGIN` | `http://localhost:5173`; exact origin, no trailing slash | Backend CORS allowlist |
| `FRONTEND_PORT` | `5173`; valid TCP port | Vite development server |
| `VITE_API_ORIGIN` | `http://localhost:8080`; origin only, no `/api/v1` or trailing slash | Frontend Axios base URL |
| `POSTGRES_PORT` | `5432`; host port for container port `5432` | Compose |
| `POSTGRES_DB` | `bluemoon` | Compose |
| `POSTGRES_USER` | `bluemoon`; local development user only | Compose |
| `POSTGRES_PASSWORD` | Required, nonempty, local-only value | Compose |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/bluemoon` | Backend running on host |
| `SPRING_DATASOURCE_USERNAME` | Match `POSTGRES_USER` locally | Backend |
| `SPRING_DATASOURCE_PASSWORD` | Match `POSTGRES_PASSWORD` locally | Backend |
| `APP_INITIAL_ADMIN_ENABLED` | `false`; set `true` only for the first deployment | Backend initial-administrator bootstrap (ADR-006) |
| `APP_INITIAL_ADMIN_EMAIL` | Empty by default; required when bootstrap is enabled; normalized to lowercase | Backend initial-administrator bootstrap |
| `APP_INITIAL_ADMIN_FULL_NAME` | `System Administrator` | Backend initial-administrator bootstrap |
| `APP_FEE_DEFAULT_RATES_ENABLED` | `false`; set `true` only for the first deployment, never on a database used for integration tests | Enters the ADR-014 operating rates (service 5,000, management 7,000 VND/m²/month from 2027-01-01) when a fee code has no rate yet |
| (v2.0) parking rates | Not configurable by environment | Parking rates (including the car fee) are entered by staff at `/parking-rates`; nothing is seeded. |
| `APP_FEE_SERVICE_RATE` / `APP_FEE_MANAGEMENT_RATE` / `APP_FEE_RATES_EFFECTIVE_FROM` | `5000` / `7000` / `2027-01-01` | Override the default rates; the effective date must be a first-of-month date |
| `APP_AUTH_JWT_SECRET` | empty | Backend JWT signing secret (>= 32 characters); blank uses an ephemeral key |
| `APP_MAIL_HOST` | Empty (email disabled); `smtp.gmail.com` for Gmail, `localhost` for Mailpit | Backend SMTP host |
| `APP_MAIL_PORT` | `587` (Gmail); `1025` for Mailpit | Backend SMTP port |
| `APP_MAIL_USERNAME` / `APP_MAIL_PASSWORD` | Empty for Mailpit; Gmail account and **app password** otherwise, local `.env` or Render only | Backend SMTP credentials |
| `APP_MAIL_FROM` | Defaults to the username | Sender address |
| `APP_MAIL_STARTTLS` | `true`; `false` for Mailpit | Require STARTTLS |

### Loading And Port Rules

- The default local topology runs both applications on the host and PostgreSQL in Compose, with a persistent volume and database health check. Each member uses their own local database.
- Compose reads the root `.env` for interpolation. Spring Boot does not automatically load this file: use `scripts/backend.ps1` or `scripts/backend.sh`, which load only the backend variables and preserve existing process environment overrides. When launching directly from an IDE or Maven, set these values in the process environment yourself.
- Frontend initialization must configure Vite's `envDir` to the repository root and read `FRONTEND_PORT` in its server configuration. Retain the default `VITE_` client exposure prefix; backend/database secrets must not be exposed to browser code.
- Use a strict frontend port so a port collision fails clearly instead of silently changing the CORS origin. If changing a port, update the corresponding origin or JDBC URL as well.
- The shared Axios base URL is an origin. Application calls use `/api/v1/...`; the health call uses `/health`.
- Production configuration comes from Render environment settings in `render.yaml` and the dashboard; local `.env` files are not deployed. Set `APP_AUTH_JWT_SECRET` (at least 32 random characters) in Render, or let the Blueprint generate it; without it every restart invalidates all access tokens.

Compose and backend launchers exist. The frontend Vite configuration reads `FRONTEND_PORT` and `VITE_API_ORIGIN` from the root `.env` through Vite's `envDir` and enforces the strict port.

## First Backend Run

1. Install JDK 17 and set `JAVA_HOME` to its installation directory. Confirm `java -version` reports Java 17. Start Docker Desktop (Linux containers on Windows) or the Docker daemon.
2. Copy `.env.example` to `.env` at the repository root. Set both database password values to the same local-only value.
3. From the repository root, run `docker compose up -d --wait`. This starts PostgreSQL and Mailpit and waits for the PostgreSQL health check. To start only the database, run `docker compose up -d --wait postgres`.
4. Run `powershell -File scripts/backend.ps1 run` on Windows, or `bash scripts/backend.sh run` on macOS/Linux.
5. Check `http://localhost:8080/health`. Expected response: `{"status":"ok"}`.
6. With `SPRING_PROFILES_ACTIVE=local`, open `http://localhost:8080/swagger-ui/index.html`. Generated docs are at `/v3/api-docs`; the reviewed source of truth remains `contracts/openapi.yaml`.

Stop the backend with Ctrl+C. `docker compose down` stops local PostgreSQL and preserves its named volume. Do not remove that volume unless intentionally discarding local data.

### Initial Administrator Bootstrap

Per ADR-006, the initial administrator is created by the backend only when bootstrap is explicitly enabled and the account store is empty. Set `APP_INITIAL_ADMIN_ENABLED=true` and `APP_INITIAL_ADMIN_EMAIL` in `.env` for that first run; the root launchers load both values. The backend then creates exactly one pending `ACCOUNT_ADMIN` and publishes the post-commit activation event. Leave bootstrap disabled afterwards; an existing account is never created, reset, or rotated by bootstrap.

Activation emails are sent through the SMTP settings above after the transaction commits (FR-AUTH-007, ADR-012). The link has the form `<FRONTEND_ORIGIN>/activate?accountId=<uuid>&token=<token>`. With `APP_MAIL_HOST` blank nothing is sent, the bootstrap logs a warning, and the account stays pending; use Mailpit, which `docker compose up -d --wait` already starts (UI at http://localhost:8025, with `APP_MAIL_HOST=localhost`, `APP_MAIL_PORT=1025`, `APP_MAIL_STARTTLS=false`), or set Gmail values and run operator recovery to get a fresh link. Operator recovery rotates the pending activation token on demand and never runs automatically:

```text
# From backend/ via the Maven Wrapper (env variables already supplied)
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--recover-initial-admin"   # Windows
bash mvnw spring-boot:run -Dspring-boot.run.arguments=--recover-initial-admin     # macOS/Linux

# Or against the packaged JAR with the documented environment variables set
java -jar target/bluemoon-backend-0.1.0-SNAPSHOT.jar --recover-initial-admin
```

Recovery is a one-off startup option, not a persistent setting: start the backend once with the option, confirm the recovery log, and stop it. Recovery is skipped with a warning when the administrator is already activated. The recovery invocation may change when email delivery and deployment configuration are finalized.

The first Maven run downloads Maven and dependencies and requires network access. The `local` profile exposes API documentation; omit it in deployed environments.

### Optional local demo dataset

To load the small fictional apartment, resident, household, ownership, and occupancy dataset into
the local Compose database, follow [`demo-seed.md`](demo-seed.md). It is an explicit transaction,
safe to repeat, and never runs during application startup.

## Application Commands

| Task | Command |
| --- | --- |
| Run backend on macOS/Linux | `bash scripts/backend.sh run` from repository root |
| Run backend on Windows | `powershell -File scripts/backend.ps1 run` from repository root |
| Test backend without DB on macOS/Linux | `bash scripts/backend.sh test` |
| Test backend without DB on Windows | `powershell -File scripts/backend.ps1 test` |
| Verify backend with PostgreSQL on macOS/Linux | `bash scripts/backend.sh verify` |
| Verify backend with PostgreSQL on Windows | `powershell -File scripts/backend.ps1 verify` |
| Direct Maven invocation | From `backend/`: `bash mvnw verify` or `.\mvnw.cmd verify`; supply environment variables first |
| Install frontend dependencies | `npm ci` from `frontend/` |
| Run frontend | `npm run dev` from `frontend/` |
| Test frontend | `npm run test` from `frontend/` |
| Browser end-to-end tests | `npm run test:e2e` from `frontend/`, against the running `app` stack |
| Run the whole stack in containers | `docker compose --profile app up -d --build --wait` from repository root |
| Lint frontend | `npm run lint` from `frontend/` |
| Check frontend formatting | `npm run format:check` from `frontend/` |
| Reformat frontend | `npm run format` from `frontend/` |
| Typecheck frontend | `npm run typecheck` from `frontend/` |
| Build frontend | `npm run build` from `frontend/` |
| Start local services (PostgreSQL and Mailpit) | `docker compose up -d --wait` from repository root |
| Run contract tests | `python -m unittest discover -s contracts/tests -v` from repository root, after `python -m pip install -r contracts/requirements-test.txt` in a virtual environment |

## Containerized Stack (Optional)

`backend/Dockerfile` and `frontend/Dockerfile` build both applications, and `compose.yaml` runs them under the `app` profile together with PostgreSQL and Mailpit:

```text
docker compose --profile app up -d --build --wait
```

- The backend container receives its database, JWT, bootstrap and fee-rate settings from the root `.env`. SMTP is fixed to the Mailpit container (`mailpit:1025`); real `APP_MAIL_*` values are not forwarded.
- `FRONTEND_ORIGIN` is derived from `FRONTEND_PORT`, and the frontend image bakes `VITE_API_ORIGIN` in at build time (public, never a secret). Rebuild with `--build` after changing either.
- Ports are the same as for host runs and bind to `127.0.0.1`, so stop a host-run backend or frontend first.
- The backend image runs as a non-root user with `-Duser.timezone=UTC`; the frontend image is unprivileged nginx with a single-page-application fallback.
- Tests are not run during the image build; CI and `scripts/backend.sh verify` cover them.
- `docker compose --profile app down` stops the stack; `-v` also removes the database volume.

## Browser End-To-End Tests

The Playwright specs in `frontend/e2e/` drive a real browser against the stack above. Prepare once:

1. Set `APP_INITIAL_ADMIN_ENABLED=true` and `APP_INITIAL_ADMIN_EMAIL=admin@example.com` in `.env` before the first start, then start the stack with the `app` profile.
2. From `frontend/`: `npm ci`, then `npx playwright install chromium`.
3. Run `npm run test:e2e`.

The first test activates the bootstrap administrator through the activation email captured by Mailpit and sets the password `E2eAdmin123`; later runs sign in with it. Override the defaults with `E2E_BASE_URL`, `E2E_API_URL`, `E2E_MAILPIT_URL`, `E2E_ADMIN_EMAIL` and `E2E_ADMIN_PASSWORD`. The specs create their own uniquely named data, but they write to the database they target, so never point them at a database you care about.

## Local Services

Compose runs PostgreSQL 18 and Mailpit, both bound only to `127.0.0.1`. PostgreSQL has a health check and a named volume mounted at `/var/lib/postgresql`, as required by the [official PostgreSQL 18 image](https://hub.docker.com/_/postgres). Database credentials and initialization variables apply when the volume is first created; editing `.env` does not change an existing database user's password.

Do not install or use yarn, pnpm, or bun. Frontend dependency changes must update both `package.json` and `package-lock.json`.

## Deployment

The deployed demonstration environment runs on free plans: a Render Static Site for the frontend, a Render Web Service on the Docker runtime for the backend, and a Neon Free PostgreSQL 18 database (ADR-021). The repository-root [`render.yaml`](../../render.yaml) Blueprint holds every non-secret setting; credentials are entered in Render and never committed. Do not set the `local` profile there.

Prerequisites: a Render account, a Neon account, and an SMTP relay that accepts port 2525 or 2587 (for example Brevo, SendGrid or Resend). Free Render services cannot reach ports 25, 465 or 587, and activation and password-reset links are never logged (ADR-006, ADR-012), so email must work before the first administrator can sign in.

1. **Create the database.** In Neon, create a project on PostgreSQL 18 in the region closest to the Render service (Singapore, matching `render.yaml`), then copy the details of its direct endpoint (the host without `-pooler`). Flyway migrates during backend startup and needs the direct endpoint. Form the JDBC URL as `jdbc:postgresql://<host>/<database>?sslmode=require`.
2. **Create the services.** In Render, choose *New > Blueprint*, connect the repository and apply `render.yaml`. Render prompts for the variables marked `sync: false`: the Neon URL, username and password, and the SMTP username, password and sender address.
3. **Check the public origins.** The Blueprint assumes `https://bluemoon-cnpm-web.onrender.com` and `https://bluemoon-cnpm-api.onrender.com`. Render appends a suffix when a subdomain is already taken; if either URL differs, update `FRONTEND_ORIGIN` and `VITE_API_ORIGIN` in `render.yaml` and redeploy both services. `FRONTEND_ORIGIN` must stay an exact origin without a trailing slash, and the frontend only picks up `VITE_API_ORIGIN` at build time.
4. **Verify.** `GET https://<api host>/health` returns `{"status":"ok"}`, and the frontend loads and reaches the API.
5. **Create the first administrator.** In the Render dashboard set `APP_INITIAL_ADMIN_ENABLED=true` and `APP_INITIAL_ADMIN_EMAIL` to your address. The restart creates one pending administrator and emails the activation link; open it, set the password, then set `APP_INITIAL_ADMIN_ENABLED=false` again.

Operational notes:

- Free services sleep after 15 idle minutes (the API) and 5 idle minutes (the database), so the first request after a pause takes about a minute. Request `/health` before demonstrating.
- The free plan includes 750 instance-hours per month: enough for one web service, not two. Do not add a second free web service to the workspace.
- There is no shell or one-off job on the free plan, so operator recovery runs through environment variables and a restart. `--recover-initial-admin` cannot be used there.
- Render deploys only committed code. With `autoDeployTrigger: checksPass`, a deploy also waits for the GitHub Actions checks to pass.
- `APP_FEE_DEFAULT_RATES_ENABLED` is enabled in the Blueprint because it only fills fee codes that have no rate yet (ADR-014); existing rates are never changed.
- Neon's default database is `neondb`, which the example JDBC URL uses. Flyway (11.7.2, from Spring Boot 3.5.16) logs `Flyway upgrade recommended: PostgreSQL 18.7 is newer than this version of Flyway`; it is a warning only. All nine migrations were applied to a Neon PostgreSQL 18.7 branch and `ddl-auto: validate` then accepted the resulting schema, so ignore it until a Spring Boot upgrade moves Flyway past PostgreSQL 17.
- Optionally, `neon init --agent <agent> --org-id <org> --project-id <project> --no-config` links the checkout to an existing Neon project: it writes the project and branch IDs to a local `.neon` file and adds `DATABASE_URL`, `DATABASE_URL_UNPOOLED`, `NEON_BRANCH`, `NEON_BRANCH_ID` and `NEON_FUNCTION_HOST_SUFFIX` to the local `.env`. Both files stay untracked, and local development still reads `SPRING_DATASOURCE_URL`, so those keys change nothing until they are copied into Render. `--no-config` is required here: without it Neon adds a `neon.ts` and JavaScript packages to this Java repository.

## Troubleshooting

- Docker engine connection errors: start Docker Desktop/the daemon and verify `docker version` reports a server before running Compose.
- No Docker available: any PostgreSQL 18 server works for `bash scripts/backend.sh verify`. Point `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` at a throwaway database; the integration tests create and use their own data, so never aim them at a database you care about.
- Maven Wrapper reports `Failed to validate Maven distribution SHA-256` on Linux: the host has no `unzip`, so the wrapper downloaded the `.tar.gz` while the pinned checksum describes the `.zip`. Install `unzip` (for example `sudo apt-get install unzip`) and rerun. The backend Dockerfile installs it for the same reason.
- Missing environment variable: use a root launcher, or set the corresponding IDE/process environment variable. Copying `.env` alone does not configure direct Maven runs.
- Database authentication failure after editing `.env`: existing volume credentials are unchanged; restore the matching local values or intentionally change the database user's password.
- A port conflict: update the service port and its corresponding origin/JDBC URL together, as listed above.
- Native PostgreSQL already uses port 5432 on the verified Windows host: its untracked `.env` uses `POSTGRES_PORT=5433` and `SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5433/bluemoon`. Other machines can keep the template's port 5432 when available.
- JDBC rejects `TimeZone: Asia/Saigon`: set the Java runtime timezone to UTC before launching Maven or the backend. On PowerShell, run `$env:JAVA_TOOL_OPTIONS = '-Duser.timezone=UTC'`, then `powershell -File scripts/backend.ps1 verify` or `powershell -File scripts/backend.ps1 run`. On macOS/Linux, prefix the command with `JAVA_TOOL_OPTIONS=-Duser.timezone=UTC`. In an IDE or deployment, use the JVM option `-Duser.timezone=UTC`. Business dates still use `Asia/Ho_Chi_Minh` as specified in the schema.
- Flyway migration failure: confirm the database is PostgreSQL 18, the configured user can install `btree_gist` and `pg_trgm`, and no schema objects were changed manually. Do not edit an applied migration; add a corrective migration.
- Flyway reports PostgreSQL 18 is newer than its tested support range: this is the Flyway 11.7.2 version managed by the approved Spring Boot release. `DatabaseSchemaIT` exercises the domain migrations on PostgreSQL 18; keep that check green and see `docs/architecture/backend.md` before changing the managed dependency.
