import { Navigate, type RouteObject } from 'react-router'
import { apartmentRoutes } from '@/features/apartment/routes'
import { personRoutes } from '@/features/person/routes'
import { temporaryRecordRoutes } from '@/features/temporary-record/routes'
import { NotFoundPage } from '../pages/NotFoundPage'
import { ShellLayout } from '@/layouts/ShellLayout'

// Route table composed by app/router (frontend.md). Feature owners expose
// their own route definitions and append them here in later milestones.
export function createRootRoutes(): RouteObject[] {
  return [
    {
      element: <ShellLayout />,
      children: [
        { path: '/', element: <Navigate to="/apartments" replace /> },
        ...apartmentRoutes,
        ...personRoutes,
        ...temporaryRecordRoutes,
        { path: '*', element: <NotFoundPage /> },
      ],
    },
  ]
}
