# Onboarding Checklist: Setup Verification

Run this checklist on each team member's machine before feature work starts. It verifies the whole local stack: PostgreSQL and Mailpit via Compose, the backend, and the frontend. Record results in the table at the end and share issues in the team chat so fixes land in the docs.

Estimated time: 30–60 minutes per machine (most of it is first-run Maven and npm downloads).

## 0. Prerequisites

| Tool | Check this | Expected |
| --- | --- | --- |
| Git | `git --version` | A currently supported version |
| JDK | `java -version` (with `JAVA_HOME` set) | Java 17 or a newer JDK that reports it compiles to 17; CI uses JDK 17 |
| Node.js | `node -v` | `v24.x` — the frontend engines field is pinned to `>=24 <25` |
| npm | `npm -v` | Supplied with the Node.js release |
| Docker | `docker version` | Client **and** server both report; Docker Desktop running |

If any prerequisite fails, stop, install it, and note the fix in the results table so the team keeps one setup story.

## 1. Get The Repository And Environment

1. Clone from GitHub: `git clone https://github.com/sieucapprovjp/BlueMoon.git` (SSH or HTTPS per your setup).
2. Copy the environment template to an untracked file: copy `.env.example` to `.env` at the repository root.
3. Fill both password values (`POSTGRES_PASSWORD`, `SPRING_DATASOURCE_PASSWORD`) with the **same** locally generated alphanumeric value. Do not quote the values.
4. Windows only, if native PostgreSQL occupies 5432: change `POSTGRES_PORT` to `5433` and `SPRING_DATASOURCE_URL` to `jdbc:postgresql://127.0.0.1:5433/bluemoon`.

**Expected:** the `.env` exists and is untracked (`git status` never shows it).

## 2. Local Services

1. Start Docker Desktop, then from the repository root: `docker compose up -d --wait`.
2. Confirm: `docker compose ps` shows PostgreSQL 18 healthy.

**Expected:** container state `healthy`. `docker compose down` later stops it and keeps the data volume.

## 3. Backend

1. Windows: `powershell -File scripts/backend.ps1 test` — macOS/Linux: `bash scripts/backend.sh test`
   **Expected:** database-independent backend tests pass.
2. Windows: `powershell -File scripts/backend.ps1 verify` — macOS/Linux: `bash scripts/backend.sh verify`
   **Expected:** all web tests and integration tests pass, including Flyway applying `V1` through `V9` from a clean database. Use a throwaway database with `APP_FEE_DEFAULT_RATES_ENABLED=false`; the integration tests create their own data.
3. Windows: `powershell -File scripts/backend.ps1 run` starts the app. Check `http://localhost:8080/health` in a browser.
   **Expected:** `{"status":"ok"}`. Then, with `SPRING_PROFILES_ACTIVE=local`, open `http://localhost:8080/swagger-ui/index.html`.
   **Expected:** Swagger UI loads (the `local` profile is active). Stop the app with Ctrl+C.

Troubleshooting pointers live at the end of `docs/development/setup.md` (timezone `Asia/Saigon` error → set JVM to UTC; Flyway version warning is expected with PostgreSQL 18).

## 4. Frontend

Run from `frontend/`:

1. `npm ci`
   **Expected:** clean install with no errors (npm may print deprecation warnings).
2. `npm run test`
   **Expected:** every test file passes.
3. `npm run lint`
   **Expected:** ESLint reports no errors.
4. `npm run format:check`
   **Expected:** "All matched files use Prettier code style!"
5. `npm run typecheck`
   **Expected:** `tsc -b` exits clean.
6. `npm run build`
   **Expected:** production build completes; `dist/index.html` exists.
7. Start the backend (`scripts/backend.ps1 run` / `backend.sh run`) and leave it up, then `npm run dev`.
   **Expected:** the dev server binds the `FRONTEND_PORT` from `.env` (default 5173); opening `http://localhost:5173` shows the sign-in page. A populated port fails fast instead of shifting ports.
8. Stop both processes.

## 5. Record Results

| Member | OS | Date | §0 Prereqs | §2 Compose | §3 Backend | §4 Frontend | Issues / fixes found |
| --- | --- | --- | --- | --- | --- | --- | --- |
|  |  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |  |

Mark each cell `✓` / `✗`. Any `✗` becomes a task in `docs/project/tasks.md` once the cause is known.

## 6. After Verification

- Confirm every member can run the full stack locally before starting feature work.
- Follow `docs/development/team_workflow.md` for owners, reviewers and the integration coordinator, and record the assignments in `docs/project/tasks.md`.
- Share any setup problem you hit in the team chat and fix the matching document.
