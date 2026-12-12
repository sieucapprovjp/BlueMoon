import type { RouteObject } from 'react-router'
import { HouseholdCreatePage } from './pages/HouseholdCreatePage'
import { HouseholdDetailPage } from './pages/HouseholdDetailPage'
import { HouseholdListPage } from './pages/HouseholdListPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const householdRoutes: RouteObject[] = [
  { path: 'households', element: <HouseholdListPage /> },
  { path: 'households/new', element: <HouseholdCreatePage /> },
  { path: 'households/:householdId', element: <HouseholdDetailPage /> },
]
