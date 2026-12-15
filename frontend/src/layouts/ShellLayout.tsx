import { Button } from '@heroui/react'
import { useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router'
import { getVisibleNavGroups, type NavGroup } from '@/app/router/navigation'
import { useAuth } from '@/features/auth/useAuth'

function SidebarNav({ groups, onNavigate }: { groups: NavGroup[]; onNavigate?: () => void }) {
  return (
    <nav
      aria-label="Điều hướng chính"
      className="flex flex-1 flex-col gap-7 overflow-y-auto px-4 py-6"
    >
      {groups.map((group) => (
        <div key={group.id} className="flex flex-col gap-1.5">
          <p className="px-3 pb-1 text-[11px] font-semibold tracking-widest text-slate-400 uppercase">
            {group.label}
          </p>
          {group.items.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              onClick={onNavigate}
              className={({ isActive }) =>
                [
                  'rounded-xl border-l-2 border-transparent px-3.5 py-2.5 text-sm transition-colors',
                  isActive
                    ? 'border-violet-300 bg-white font-semibold text-slate-900'
                    : 'text-slate-200 hover:bg-white/10 hover:text-white',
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
  const roleLabel = account?.role === 'ACCOUNT_ADMIN' ? 'Quản trị viên' : 'Nhân viên'

  return (
    <div className="bg-default-50 flex min-h-screen">
      {/* Desktop sidebar */}
      <aside className="sticky top-0 hidden h-screen w-72 shrink-0 flex-col border-r border-slate-800 bg-slate-900 text-white md:flex">
        <div className="flex h-20 flex-col justify-center border-b border-slate-800 px-6">
          <Link to="/" className="text-xl leading-tight font-bold tracking-tight text-white">
            BlueMoon
          </Link>
          <p className="mt-1 text-xs text-slate-400">Quản lý vận hành</p>
        </div>
        <SidebarNav groups={groups} />
        <div className="border-t border-slate-800 p-4">
          <div className="flex items-center gap-3 rounded-xl bg-white/10 px-3 py-3">
            <span className="flex size-9 shrink-0 items-center justify-center rounded-full bg-white/10 text-sm font-semibold text-white">
              {account?.fullName.charAt(0).toUpperCase() ?? 'B'}
            </span>
            <div className="min-w-0">
              <p className="truncate text-sm text-slate-100">{account?.email}</p>
              <p className="mt-0.5 text-xs text-slate-400">{roleLabel}</p>
            </div>
          </div>
        </div>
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
            className="fixed inset-0 bg-black/40 backdrop-blur-[2px]"
            onClick={() => setMobileOpen(false)}
          />
          <aside className="relative z-10 flex w-72 max-w-[85vw] flex-col border-r border-slate-800 bg-slate-900 text-white shadow-2xl">
            <div className="flex h-20 items-center justify-between border-b border-slate-800 px-4">
              <Link
                to="/"
                className="text-lg font-bold tracking-tight text-white"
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
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between gap-3 border-b border-default bg-background/95 px-4 shadow-sm backdrop-blur md:px-8">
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
          <div className="ml-auto flex min-w-0 items-center gap-2 sm:gap-4">
            <Link
              to="/account"
              className="hidden min-w-0 text-right text-sm underline-offset-2 hover:underline sm:block"
            >
              <span className="block truncate font-medium text-foreground">
                {account?.fullName}
              </span>
              <span className="text-default-500 mt-0.5 block text-xs">{roleLabel}</span>
            </Link>
            <Button
              size="sm"
              variant="secondary"
              aria-label="Đăng xuất"
              onPress={() => void signOut()}
            >
              <span className="sm:hidden">Thoát</span>
              <span className="hidden sm:inline">Đăng xuất</span>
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
