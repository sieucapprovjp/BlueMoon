import type { RouteObject } from 'react-router'
import { RequireAdmin } from './components/RequireAdmin'
import { AccountsPage } from './pages/AccountsPage'
import { ProfilePage } from './pages/ProfilePage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const accountRoutes: RouteObject[] = [
  { path: 'account', element: <ProfilePage /> },
  { element: <RequireAdmin />, children: [{ path: 'accounts', element: <AccountsPage /> }] },
]
