import type { RouteObject } from 'react-router'
import { BillingCyclesPage } from './pages/BillingCyclesPage'
import { BillingWizardPage } from './pages/BillingWizardPage'
import { ChargesPage } from './pages/ChargesPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const billingRoutes: RouteObject[] = [
  { path: 'billing', element: <BillingCyclesPage /> },
  { path: 'billing/new', element: <BillingWizardPage /> },
  { path: 'charges', element: <ChargesPage /> },
]
