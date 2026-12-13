import type { RouteObject } from 'react-router'
import { ContributionReceiptCreatePage } from './pages/ContributionReceiptCreatePage'
import { ContributionReceiptListPage } from './pages/ContributionReceiptListPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const contributionReceiptRoutes: RouteObject[] = [
  { path: 'contribution-receipts', element: <ContributionReceiptListPage /> },
  { path: 'contribution-receipts/new', element: <ContributionReceiptCreatePage /> },
]
