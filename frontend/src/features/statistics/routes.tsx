import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const statisticsRoutes: RouteObject[] = [
  {
    path: 'statistics',
    ...lazyPage(() => import('./pages/StatisticsPage').then((m) => m.StatisticsPage)),
  },
]
