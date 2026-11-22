import type { RouteObject } from 'react-router'
import { PersonFormPage } from './pages/PersonFormPage'
import { PersonListPage } from './pages/PersonListPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const personRoutes: RouteObject[] = [
  { path: 'people', element: <PersonListPage /> },
  { path: 'people/new', element: <PersonFormPage /> },
  { path: 'people/:id/edit', element: <PersonFormPage /> },
]
