import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Public routes live outside the shell and the RequireAuth guard (A5/A6).
export const publicAuthRoutes: RouteObject[] = [
  { path: '/login', ...lazyPage(() => import('./pages/LoginPage').then((m) => m.LoginPage)) },
  {
    path: '/activate',
    ...lazyPage(() => import('./pages/ActivatePage').then((m) => m.ActivatePage)),
  },
  {
    path: '/forgot-password',
    ...lazyPage(() => import('./pages/ForgotPasswordPage').then((m) => m.ForgotPasswordPage)),
  },
  {
    path: '/reset-password',
    ...lazyPage(() => import('./pages/ResetPasswordPage').then((m) => m.ResetPasswordPage)),
  },
]
