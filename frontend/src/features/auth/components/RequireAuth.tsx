import { Navigate, Outlet, useLocation } from 'react-router'
import { useAuth } from '../useAuth'

// A6 route guard: every product route sits below this layout route. Both roles
// (ACCOUNT_ADMIN, STAFF) may use all v1.0 feature screens (FR-AUTH-014), so the
// guard only needs to know whether a session exists.
export function RequireAuth() {
  const { status } = useAuth()
  const location = useLocation()

  if (status === 'loading') {
    return (
      <p role="status" className="text-default-500 p-6 text-sm">
        Đang khôi phục phiên đăng nhập…
      </p>
    )
  }
  if (status === 'anonymous') {
    return (
      <Navigate to="/login" replace state={{ from: `${location.pathname}${location.search}` }} />
    )
  }
  return <Outlet />
}
