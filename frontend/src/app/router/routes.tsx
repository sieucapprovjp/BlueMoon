import type { RouteObject } from 'react-router'
import { PlaceholderPage } from '../pages/PlaceholderPage'
import { NotFoundPage } from '../pages/NotFoundPage'
import { ShellLayout } from '@/layouts/ShellLayout'

// Route table composed by app/router (frontend.md). Feature owners expose
// their own route definitions and append them here in later milestones.
export function createRootRoutes(): RouteObject[] {
  return [
    {
      element: <ShellLayout />,
      children: [
        { path: '/', element: <PlaceholderPage /> },
        { path: '*', element: <NotFoundPage /> },
      ],
    },
  ]
}
