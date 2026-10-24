import type { RouteObject } from 'react-router'
import { ApartmentFormPage } from './pages/ApartmentFormPage'
import { ApartmentListPage } from './pages/ApartmentListPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const apartmentRoutes: RouteObject[] = [
  { path: 'apartments', element: <ApartmentListPage /> },
  { path: 'apartments/new', element: <ApartmentFormPage /> },
  { path: 'apartments/:id/edit', element: <ApartmentFormPage /> },
]
