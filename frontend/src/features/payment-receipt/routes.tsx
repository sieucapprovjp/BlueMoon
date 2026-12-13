import type { RouteObject } from 'react-router'
import { PaymentReceiptCreatePage } from './pages/PaymentReceiptCreatePage'
import { PaymentReceiptListPage } from './pages/PaymentReceiptListPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const paymentReceiptRoutes: RouteObject[] = [
  { path: 'payment-receipts', element: <PaymentReceiptListPage /> },
  { path: 'payment-receipts/new', element: <PaymentReceiptCreatePage /> },
]
