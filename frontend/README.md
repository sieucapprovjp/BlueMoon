# BlueMoon Frontend

React 19 + TypeScript 6 single-page application for the BlueMoon apartment management system.

## Stack

- Vite 8, React 19, TypeScript 6 (Java-adjacent version pinned in `package.json`)
- HeroUI 3 with Tailwind CSS 4 (`@tailwindcss/vite` plugin)
- React Router 8, TanStack Query 5, Axios 1
- Vitest 5 + React Testing Library
- ESLint 9 (flat config) + Prettier with the Tailwind class-sorting plugin

Node.js 24 LTS is required (`engines` field is pinned to `>=24 <25`). Use npm only; do not add yarn, pnpm, or bun lockfiles.

## Getting started

From the repository root, create the untracked `.env` (copy `.env.example`) so Vite can read `FRONTEND_PORT` and `VITE_API_ORIGIN`. `envDir` is pointed at the repository root by `vite.config.ts`.

```sh
npm ci
npm run dev
```

The dev server binds to `FRONTEND_PORT` (default 5173) with `strictPort` — a port collision fails instead of silently changing the CORS origin. The backend must be running and reachable at `VITE_API_ORIGIN` (origin only, no `/api/v1` suffix or trailing slash).

## Scripts

| Command                | Purpose                                 |
| ---------------------- | --------------------------------------- |
| `npm run dev`          | Development server with hot reload      |
| `npm test`             | Vitest run                              |
| `npm run lint`         | ESLint check                            |
| `npm run format:check` | Prettier format check                   |
| `npm run format`       | Reformat with Prettier                  |
| `npm run typecheck`    | `tsc -b` typecheck                      |
| `npm run build`        | Typecheck + production build to `dist/` |
| `npm run preview`      | Preview the production build            |

## Structure

- `src/app/` — providers (React Query + Router composed in `AppProviders`), route composition, shared pages
- `src/layouts/` — application shell layout
- `src/lib/api/` — Axios instance (origin-only base URL) and typed API helpers
- `src/features/<feature>/` — business features are added here (api, components, pages, types)
- `src/styles/global.css` — Tailwind + HeroUI style entry

See `docs/architecture/frontend.md` for the full architecture description.
