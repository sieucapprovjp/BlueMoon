import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const vehicleRoutes: RouteObject[] = [
  {
    path: 'vehicles',
    ...lazyPage(() => import('./pages/VehicleListPage').then((m) => m.VehicleListPage)),
  },
  {
    path: 'vehicles/new',
    ...lazyPage(() => import('./pages/VehicleRegisterPage').then((m) => m.VehicleRegisterPage)),
  },
]
