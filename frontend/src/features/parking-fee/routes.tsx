import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const parkingFeeRoutes: RouteObject[] = [
  {
    path: 'parking-rates',
    ...lazyPage(() => import('./pages/ParkingRatesPage').then((m) => m.ParkingRatesPage)),
  },
  {
    path: 'parking-rates/new',
    ...lazyPage(() => import('./pages/ParkingRateCreatePage').then((m) => m.ParkingRateCreatePage)),
  },
  {
    path: 'parking-charges',
    ...lazyPage(() => import('./pages/ParkingChargesPage').then((m) => m.ParkingChargesPage)),
  },
  {
    path: 'parking-charges/new',
    ...lazyPage(() =>
      import('./pages/ParkingChargeWizardPage').then((m) => m.ParkingChargeWizardPage),
    ),
  },
]
