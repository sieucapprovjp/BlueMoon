import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'
import { RequireAdmin } from './components/RequireAdmin'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const accountRoutes: RouteObject[] = [
  { path: 'account', ...lazyPage(() => import('./pages/ProfilePage').then((m) => m.ProfilePage)) },
  {
    element: <RequireAdmin />,
    children: [
      {
        path: 'accounts',
        ...lazyPage(() => import('./pages/AccountsPage').then((m) => m.AccountsPage)),
      },
    ],
  },
]
