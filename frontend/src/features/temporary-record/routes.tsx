import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const temporaryRecordRoutes: RouteObject[] = [
  {
    path: 'temporary-absences',
    ...lazyPage(
      () => import('./pages/TemporaryRecordListPage').then((m) => m.TemporaryRecordListPage),
      { kind: 'absence' },
    ),
  },
  {
    path: 'temporary-absences/new',
    ...lazyPage(
      () => import('./pages/TemporaryRecordFormPage').then((m) => m.TemporaryRecordFormPage),
      { kind: 'absence' },
    ),
  },
  {
    path: 'temporary-residences',
    ...lazyPage(
      () => import('./pages/TemporaryRecordListPage').then((m) => m.TemporaryRecordListPage),
      { kind: 'residence' },
    ),
  },
  {
    path: 'temporary-residences/new',
    ...lazyPage(
      () => import('./pages/TemporaryRecordFormPage').then((m) => m.TemporaryRecordFormPage),
      { kind: 'residence' },
    ),
  },
]
