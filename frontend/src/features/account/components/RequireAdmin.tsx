import { Navigate, Outlet } from 'react-router'
import { useAuth } from '@/features/auth/useAuth'

// Only ACCOUNT_ADMIN manages accounts (FR-AUTH-014); the backend enforces the same rule.
export function RequireAdmin() {
  const { account } = useAuth()
  if (account?.role !== 'ACCOUNT_ADMIN') return <Navigate to="/" replace />
  return <Outlet />
}
