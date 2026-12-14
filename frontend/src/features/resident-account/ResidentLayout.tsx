import { Button } from '@heroui/react'
import { Outlet } from 'react-router'
import { useResidentAuth } from './useResidentAuth'

export function ResidentLayout() {
  const { signOut } = useResidentAuth()
  return (
    <div className="min-h-screen bg-background">
      <header className="flex h-14 items-center justify-between border-b border-default px-5">
        <span className="font-semibold">BlueMoon · Cổng cư dân</span>
        <Button size="sm" variant="secondary" onPress={() => void signOut()}>
          Đăng xuất
        </Button>
      </header>
      <main className="mx-auto flex max-w-6xl flex-col gap-6 p-4 md:p-6">
        <Outlet />
      </main>
    </div>
  )
}
