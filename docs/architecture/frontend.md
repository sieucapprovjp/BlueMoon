# Frontend

## Status

The frontend application shell is initialized: Vite 8 + React 19 + TypeScript 6, HeroUI 3 with Tailwind CSS 4, React Query and React Router providers, an Axios API boundary, Vitest with React Testing Library, and ESLint 9 + Prettier tooling. Product features are not started; the shell covers placeholder pages only. Frontend checks (lint, formatting, typecheck, build, tests) run in CI.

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
      router/                      # route composition
      pages/                       # shared placeholder and error pages
    layouts/ShellLayout.tsx
    lib/api/                       # Axios instance and typed health call
    components/                    # reusable UI (created when needed)
    features/                      # business features (created per feature)
      <feature>/api, components, pages, types
    styles/global.css              # Tailwind 4 + HeroUI styles entry
    test/setup.ts                  # Vitest + jest-dom setup
  eslint.config.js                 # ESLint 9 flat config
  .prettierrc.json / .prettierignore
```

Colocate component and hook tests as `*.test.ts` or `*.test.tsx`. Feature owners expose their route definitions for composition by `app/router`; the application shell and providers remain shared. `components` contains reusable UI, while business-specific UI stays in the feature.

## State And Data

- Server-state approach: TanStack Query
- Local-state approach: React component state; use context for genuinely shared UI state when needed
- Form handling: to be defined
- HTTP client: a configured Axios instance at the API boundary
- Routing: React Router
- Authentication state and token storage: to be defined before implementation

## User Experience Requirements

- Support the target devices defined in the PRD.
- Meet the approved accessibility target.
- Avoid exposing internal error details.
- Preserve clear feedback for asynchronous actions.

## UI Policy

HeroUI is the component library and Tailwind CSS is the styling system. Material UI, Ant Design, Bootstrap, and other component libraries require an accepted architecture decision before adoption.

## Verification

Use Vitest and React Testing Library for frontend behavior. `npm run lint`, `npm run format:check`, `npm run typecheck`, `npm run build`, and `npm run test` must pass before merging; CI executes them from `frontend/`.
