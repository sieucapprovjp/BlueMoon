import { Navigate, Outlet } from 'react-router'
import { ResidentAuthProvider } from './ResidentAuthContext'
import { useResidentAuth } from './useResidentAuth'

export function ResidentAuthBoundary() {
  return (
    <ResidentAuthProvider>
      <Outlet />
    </ResidentAuthProvider>
  )
}

export function RequireResidentAuth() {
  const { status } = useResidentAuth()
  if (status === 'loading') {
    return (
      <p role="status" className="text-default-500 p-6 text-sm">
        Đang khôi phục phiên cư dân…
      </p>
    )
  }
  if (status === 'anonymous') return <Navigate to="/resident/login" replace />
  return <Outlet />
}
