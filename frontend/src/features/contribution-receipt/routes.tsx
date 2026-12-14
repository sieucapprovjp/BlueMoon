import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const contributionReceiptRoutes: RouteObject[] = [
  {
    path: 'contribution-receipts',
    ...lazyPage(() =>
      import('./pages/ContributionReceiptListPage').then((m) => m.ContributionReceiptListPage),
    ),
  },
  {
    path: 'contribution-receipts/new',
    ...lazyPage(() =>
      import('./pages/ContributionReceiptCreatePage').then((m) => m.ContributionReceiptCreatePage),
    ),
  },
]
