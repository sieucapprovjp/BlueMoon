import type { RouteObject } from 'react-router'
import { VehicleListPage } from './pages/VehicleListPage'
import { VehicleRegisterPage } from './pages/VehicleRegisterPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const vehicleRoutes: RouteObject[] = [
  { path: 'vehicles', element: <VehicleListPage /> },
  { path: 'vehicles/new', element: <VehicleRegisterPage /> },
]
