import type { RouteObject } from 'react-router'
import { FeeRateCreatePage } from './pages/FeeRateCreatePage'
import { FeeRateListPage } from './pages/FeeRateListPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const feeRateRoutes: RouteObject[] = [
  { path: 'fee-rates', element: <FeeRateListPage /> },
  { path: 'fee-rates/new', element: <FeeRateCreatePage /> },
]
