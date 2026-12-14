import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const apartmentRoutes: RouteObject[] = [
  {
    path: 'apartments',
    ...lazyPage(() => import('./pages/ApartmentListPage').then((m) => m.ApartmentListPage)),
  },
  {
    path: 'apartments/new',
    ...lazyPage(() => import('./pages/ApartmentFormPage').then((m) => m.ApartmentFormPage)),
  },
  {
    path: 'apartments/:id',
    ...lazyPage(() => import('./pages/ApartmentDetailPage').then((m) => m.ApartmentDetailPage)),
  },
  {
    path: 'apartments/:id/edit',
    ...lazyPage(() => import('./pages/ApartmentFormPage').then((m) => m.ApartmentFormPage)),
  },
]
