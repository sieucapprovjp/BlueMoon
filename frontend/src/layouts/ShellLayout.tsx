import { Button } from '@heroui/react'
import { Link, NavLink, Outlet } from 'react-router'
import { useAuth } from '@/features/auth/useAuth'

// Shared application shell with the signed-in account and sign-out action (A5/A6).
export function ShellLayout() {
  const { account, signOut } = useAuth()
  return (
    <div className="flex min-h-screen flex-col">
      <header className="flex items-center gap-6 border-b border-default px-6 py-3">
        <span className="text-lg font-semibold">BlueMoon</span>
        <nav aria-label="Điều hướng chính" className="flex flex-wrap gap-x-6 gap-y-2">
          <NavLink
            to="/apartments"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Căn hộ
          </NavLink>
          <NavLink
            to="/people"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Cư dân
          </NavLink>
          <NavLink
            to="/households"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Hộ gia đình
          </NavLink>
          <NavLink
            to="/temporary-absences"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Tạm vắng
          </NavLink>
          <NavLink
            to="/temporary-residences"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Tạm trú
          </NavLink>
          <NavLink
            to="/fee-rates"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Mức phí
          </NavLink>
          <NavLink
            to="/contribution-campaigns"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Ủng hộ
          </NavLink>
          <NavLink
            to="/billing"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Kỳ thu
          </NavLink>
          <NavLink
            to="/payment-receipts"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Phiếu thu
          </NavLink>
          <NavLink
            to="/contribution-receipts"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Phiếu đóng góp
          </NavLink>
          <NavLink
            to="/statistics"
            className={({ isActive }) =>
              isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
            }
          >
            Thống kê
          </NavLink>
          {account?.role === 'ACCOUNT_ADMIN' ? (
            <NavLink
              to="/accounts"
              className={({ isActive }) =>
                isActive ? 'text-primary text-sm font-medium' : 'text-default-500 text-sm'
              }
            >
              Tài khoản
            </NavLink>
          ) : null}
        </nav>
        <div className="ml-auto flex items-center gap-3">
          <Link
            to="/account"
            className="text-default-500 text-sm underline-offset-2 hover:underline"
          >
            {account?.fullName}
          </Link>
          <Button size="sm" variant="secondary" onPress={() => void signOut()}>
            Đăng xuất
          </Button>
        </div>
      </header>
      <Outlet />
    </div>
  )
}
