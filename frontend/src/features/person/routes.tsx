import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const personRoutes: RouteObject[] = [
  {
    path: 'people',
    ...lazyPage(() => import('./pages/PersonListPage').then((m) => m.PersonListPage)),
  },
  {
    path: 'people/new',
    ...lazyPage(() => import('./pages/PersonFormPage').then((m) => m.PersonFormPage)),
  },
  {
    path: 'people/:id/edit',
    ...lazyPage(() => import('./pages/PersonFormPage').then((m) => m.PersonFormPage)),
  },
]
