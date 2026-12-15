import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const householdRoutes: RouteObject[] = [
  {
    path: 'households',
    ...lazyPage(() => import('./pages/HouseholdListPage').then((m) => m.HouseholdListPage)),
  },
  {
    path: 'households/new',
    ...lazyPage(() => import('./pages/HouseholdCreatePage').then((m) => m.HouseholdCreatePage)),
  },
  {
    path: 'households/:householdId',
    ...lazyPage(() => import('./pages/HouseholdDetailPage').then((m) => m.HouseholdDetailPage)),
  },
]
