import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const paymentReceiptRoutes: RouteObject[] = [
  {
    path: 'payment-receipts',
    ...lazyPage(() =>
      import('./pages/PaymentReceiptListPage').then((m) => m.PaymentReceiptListPage),
    ),
  },
  {
    path: 'payment-receipts/new',
    ...lazyPage(() =>
      import('./pages/PaymentReceiptCreatePage').then((m) => m.PaymentReceiptCreatePage),
    ),
  },
]
