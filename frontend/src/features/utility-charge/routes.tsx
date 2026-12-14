import type { RouteObject } from 'react-router'
import { UtilityChargesPage } from './pages/UtilityChargesPage'
import { UtilityNoticeCreatePage } from './pages/UtilityNoticeCreatePage'
import { UtilityNoticesPage } from './pages/UtilityNoticesPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const utilityChargeRoutes: RouteObject[] = [
  { path: 'utility-notices', element: <UtilityNoticesPage /> },
  { path: 'utility-notices/new', element: <UtilityNoticeCreatePage /> },
  { path: 'utility-charges', element: <UtilityChargesPage /> },
]
