import type { RouteObject } from 'react-router'
import { ParkingChargesPage } from './pages/ParkingChargesPage'
import { ParkingChargeWizardPage } from './pages/ParkingChargeWizardPage'
import { ParkingRateCreatePage } from './pages/ParkingRateCreatePage'
import { ParkingRatesPage } from './pages/ParkingRatesPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const parkingFeeRoutes: RouteObject[] = [
  { path: 'parking-rates', element: <ParkingRatesPage /> },
  { path: 'parking-rates/new', element: <ParkingRateCreatePage /> },
  { path: 'parking-charges', element: <ParkingChargesPage /> },
  { path: 'parking-charges/new', element: <ParkingChargeWizardPage /> },
]
