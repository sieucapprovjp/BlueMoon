import type { RouteObject } from 'react-router'
import { TemporaryRecordFormPage } from './pages/TemporaryRecordFormPage'
import { TemporaryRecordListPage } from './pages/TemporaryRecordListPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const temporaryRecordRoutes: RouteObject[] = [
  { path: 'temporary-absences', element: <TemporaryRecordListPage kind="absence" /> },
  { path: 'temporary-absences/new', element: <TemporaryRecordFormPage kind="absence" /> },
  { path: 'temporary-residences', element: <TemporaryRecordListPage kind="residence" /> },
  { path: 'temporary-residences/new', element: <TemporaryRecordFormPage kind="residence" /> },
]
