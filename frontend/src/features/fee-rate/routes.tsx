import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const feeRateRoutes: RouteObject[] = [
  {
    path: 'fee-rates',
    ...lazyPage(() => import('./pages/FeeRateListPage').then((m) => m.FeeRateListPage)),
  },
  {
    path: 'fee-rates/new',
    ...lazyPage(() => import('./pages/FeeRateCreatePage').then((m) => m.FeeRateCreatePage)),
  },
]
