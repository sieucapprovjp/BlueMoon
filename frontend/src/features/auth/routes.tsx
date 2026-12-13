import type { RouteObject } from 'react-router'
import { ActivatePage } from './pages/ActivatePage'
import { LoginPage } from './pages/LoginPage'

// Public routes live outside the shell and the RequireAuth guard (A5/A6).
export const publicAuthRoutes: RouteObject[] = [
  { path: '/login', element: <LoginPage /> },
  { path: '/activate', element: <ActivatePage /> },
]
