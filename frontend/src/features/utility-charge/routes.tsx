import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const utilityChargeRoutes: RouteObject[] = [
  {
    path: 'utility-notices',
    ...lazyPage(() => import('./pages/UtilityNoticesPage').then((m) => m.UtilityNoticesPage)),
  },
  {
    path: 'utility-notices/new',
    ...lazyPage(() =>
      import('./pages/UtilityNoticeCreatePage').then((m) => m.UtilityNoticeCreatePage),
    ),
  },
  {
    path: 'utility-charges',
    ...lazyPage(() => import('./pages/UtilityChargesPage').then((m) => m.UtilityChargesPage)),
  },
]
