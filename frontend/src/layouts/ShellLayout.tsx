import { Button } from '@heroui/react'
import { useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router'
import { getVisibleNavGroups, type NavGroup } from '@/app/router/navigation'
import { useAuth } from '@/features/auth/useAuth'

function SidebarNav({ groups, onNavigate }: { groups: NavGroup[]; onNavigate?: () => void }) {
  return (
    <nav
      aria-label="Điều hướng chính"
      className="flex flex-1 flex-col gap-6 overflow-y-auto px-3 py-4"
    >
      {groups.map((group) => (
        <div key={group.id} className="flex flex-col gap-1">
          <p className="text-default-500 px-3 pb-1 text-xs font-semibold tracking-wider uppercase">
            {group.label}
          </p>
          {group.items.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              onClick={onNavigate}
              className={({ isActive }) =>
                [
                  'rounded-lg px-3 py-2 text-sm transition-colors',
                  isActive
                    ? 'bg-primary/10 text-primary font-medium'
                    : 'text-default-600 hover:bg-default-100 hover:text-foreground',
                ].join(' ')
              }
            >
              {item.label}
            </NavLink>
          ))}
        </div>
      ))}
    </nav>
  )
}

// Shared application shell with grouped sidebar navigation and signed-in account controls.
export function ShellLayout() {
  const { account, signOut } = useAuth()
  const [mobileOpen, setMobileOpen] = useState(false)
  const groups = getVisibleNavGroups(account?.role)

  return (
    <div className="flex min-h-screen bg-background">
      {/* Desktop sidebar */}
      <aside className="hidden w-64 shrink-0 flex-col border-r border-default md:flex">
        <div className="flex h-14 items-center border-b border-default px-6">
          <Link to="/" className="text-lg font-semibold tracking-tight">
            BlueMoon
          </Link>
        </div>
        <SidebarNav groups={groups} />
      </aside>

      {/* Mobile drawer */}
      {mobileOpen ? (
        <div
          className="fixed inset-0 z-50 flex md:hidden"
          role="dialog"
          aria-modal="true"
          aria-label="Menu điều hướng"
        >
          <button
            type="button"
            aria-label="Đóng menu điều hướng"
            className="fixed inset-0 bg-black/40"
            onClick={() => setMobileOpen(false)}
          />
          <aside className="relative z-10 flex w-64 max-w-[80vw] flex-col border-r border-default bg-background shadow-lg">
            <div className="flex h-14 items-center justify-between border-b border-default px-4">
              <Link
                to="/"
                className="text-lg font-semibold tracking-tight"
                onClick={() => setMobileOpen(false)}
              >
                BlueMoon
              </Link>
              <Button size="sm" variant="ghost" onPress={() => setMobileOpen(false)}>
                Đóng
              </Button>
            </div>
            <SidebarNav groups={groups} onNavigate={() => setMobileOpen(false)} />
          </aside>
        </div>
      ) : null}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex h-14 items-center justify-between gap-3 border-b border-default px-4 md:px-6">
          <div className="flex items-center gap-3 md:hidden">
            <Button
              size="sm"
              variant="secondary"
              aria-label="Mở menu điều hướng"
              onPress={() => setMobileOpen(true)}
            >
              Menu
            </Button>
            <Link to="/" className="text-base font-semibold">
              BlueMoon
            </Link>
          </div>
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
        <main className="min-w-0 flex-1">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
