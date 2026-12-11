import type { RouteObject } from 'react-router'
import { ApartmentFormPage } from './pages/ApartmentFormPage'
import { ApartmentListPage } from './pages/ApartmentListPage'
import { ApartmentDetailPage } from './pages/ApartmentDetailPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const apartmentRoutes: RouteObject[] = [
  { path: 'apartments', element: <ApartmentListPage /> },
  { path: 'apartments/new', element: <ApartmentFormPage /> },
  { path: 'apartments/:id', element: <ApartmentDetailPage /> },
  { path: 'apartments/:id/edit', element: <ApartmentFormPage /> },
]
