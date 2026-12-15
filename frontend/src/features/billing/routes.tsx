import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const billingRoutes: RouteObject[] = [
  {
    path: 'billing',
    ...lazyPage(() => import('./pages/BillingCyclesPage').then((m) => m.BillingCyclesPage)),
  },
  {
    path: 'billing/new',
    ...lazyPage(() => import('./pages/BillingWizardPage').then((m) => m.BillingWizardPage)),
  },
  { path: 'charges', ...lazyPage(() => import('./pages/ChargesPage').then((m) => m.ChargesPage)) },
]
