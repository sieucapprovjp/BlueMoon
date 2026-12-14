# Frontend

## Status

The frontend application shell is initialized: Vite 8 + React 19 + TypeScript 6, HeroUI 3 with Tailwind CSS 4, React Query and React Router providers, an Axios API boundary, Vitest with React Testing Library, and ESLint 9 + Prettier tooling. Five product slices are implemented: the apartment feature (`src/features/apartment`), the person feature (`src/features/person`), the temporary absence/residence feature (`src/features/temporary-record`, D3), the fee-rate feature (`src/features/fee-rate`, E1: list/filter, create, close), and the contribution-campaign feature (`src/features/contribution-campaign`, E1: list/filter, create/edit draft, activate/close/cancel). All follow the contract-first approach with typed API boundaries, TanStack Query hooks, filter/validation helpers, HeroUI tables/forms/dialogs, and Vietnamese UI copy. The temporary-record, fee-rate, and campaign slices consume the flat pagination fields their contracts define. `PageMetadata` is extracted into `src/lib/api/types.ts` as a shared type. Frontend checks (lint, formatting, typecheck, build, tests) run in CI.

## Stack

- Node.js 24 LTS and npm
- React 19 with TypeScript 6
- Vite 8
- HeroUI 3 and Tailwind CSS 4
- React Router 8
- Axios 1
- TanStack Query 5
- Vitest and React Testing Library
- ESLint and Prettier

Exact dependency versions are locked by `package.json` and `package-lock.json`. Do not add yarn, pnpm, or bun lockfiles.

## Responsibilities

- Present accessible user interfaces.
- Validate input for usability while treating the backend as authoritative.
- Integrate only through documented contracts.
- Handle loading, empty, success, and error states.

## Structure

The agreed layout; existing paths are implemented, future paths are created as features need them:

```text
frontend/
  src/
    app/
      providers/AppProviders.tsx   # React Query + Router providers
      router/                      # route composition and grouped navigation config
      pages/                       # shared error pages
    layouts/ShellLayout.tsx        # grouped sidebar + mobile drawer + topbar
    lib/
      api/                         # Axios instance, download, error normalization, shared types
      format/                      # shared currency, date, and number formatters
    components/                    # reusable UI (RemoteSelect, ui/, pickers/)
    features/                      # business features (created per feature)
      <feature>/api, components, pages, queries, types
    styles/global.css              # Tailwind 4 + HeroUI styles entry
    test/setup.ts                  # Vitest + jest-dom setup
  eslint.config.js                 # ESLint 9 flat config
  .prettierrc.json / .prettierignore
```

The v2.0 features are `features/vehicle` (registration, list, edit, deregister), `features/parking-fee` (rates, monthly preview/confirm wizard, charge list with reasoned void and replace) and `features/utility-charge` (notices with reasoned void and replacement, charge list). Each follows the same `api`, `queries`, `types`, `components`, `pages`, `routes.tsx` layout and uses HeroUI only. The receipt form chooses a charge family and mounts only that family's picker; the statistics page reuses the parking and utility panels already on `main`, and the resident portal adds a read-only `ResidentChargesSection` fed by `GET /resident/charges`. Shared pieces added for reuse: `components/ui/ReasonDialog` (confirmed action with a required reason) and `lib/format/date#businessToday`.

Colocate component and hook tests as `*.test.ts` or `*.test.tsx`. Feature owners expose their route definitions for composition by `app/router`; the application shell and providers remain shared. `components` contains reusable UI, while business-specific UI stays in the feature.

## State And Data

- Server-state approach: TanStack Query
- Local-state approach: React component state; use context for genuinely shared UI state when needed
- Form handling: React controlled component state plus HeroUI `TextField`/`NumberField` composition. Feature-local validation helpers (for example `features/apartment/validation.ts`) produce field errors for usability, while API field errors from `422`/`409` responses are mapped back onto the same fields. No form library is used in v1.
- HTTP client: a configured Axios instance at the API boundary
- Routing: React Router
- Authentication state and token storage: staff `AuthProvider` (`features/auth`) and resident `ResidentAuthProvider` (`features/resident-account`) keep separate identities, API clients, and refresh tokens. Both access tokens live in memory only; refresh tokens are stored separately in `localStorage` so reloads can restore their respective sessions. Each client handles refresh independently and routes residents only through `/resident/login`, `/resident/activate`, and the protected `/resident` portal. The portal renders household-scoped members and financial information without exposing personal contact details. Because `localStorage` is readable by script, the app must stay free of unsanitized HTML; moving refresh tokens to `HttpOnly` cookies would need a backend decision and a new ADR.

## User Experience Requirements

- Support the target devices defined in the PRD.
- Meet the approved accessibility target.
- Avoid exposing internal error details.
- Preserve clear feedback for asynchronous actions.

## UI Policy

HeroUI is the component library and Tailwind CSS is the styling system. Material UI, Ant Design, Bootstrap, and other component libraries require an accepted architecture decision before adoption.

## Verification

Use Vitest and React Testing Library for frontend behavior. `npm run lint`, `npm run format:check`, `npm run typecheck`, `npm run build`, and `npm run test` must pass before merging; CI executes them from `frontend/`.
