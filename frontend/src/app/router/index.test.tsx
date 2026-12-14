import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { AuthContext, type AuthState } from '@/features/auth/authContext'
import { createRootRoutes } from './routes'

vi.mock('@/features/apartment/api/apartments', () => ({
  listApartments: vi.fn().mockResolvedValue({
    items: [],
    page: { page: 0, size: 20, totalElements: 0, totalPages: 0 },
  }),
  getApartment: vi.fn(),
  createApartment: vi.fn(),
  updateApartment: vi.fn(),
  retireApartment: vi.fn(),
  restoreApartment: vi.fn(),
}))

vi.mock('@/features/temporary-record/api/temporaryRecords', () => ({
  listTemporaryRecords: vi.fn().mockResolvedValue({
    items: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
  }),
  registerTemporaryRecord: vi.fn(),
  endTemporaryRecord: vi.fn(),
  cancelTemporaryRecord: vi.fn(),
}))

vi.mock('@/features/person/api/people', () => ({
  listPeople: vi.fn().mockResolvedValue({
    items: [],
    page: { page: 0, size: 20, totalElements: 0, totalPages: 0 },
  }),
  getPerson: vi.fn(),
}))

const signedIn: AuthState = {
  status: 'authenticated',
  account: {
    id: '019ac400-0000-7000-8000-0000000000a1',
    email: 'staff@example.com',
    fullName: 'Nhân viên Một',
    role: 'STAFF',
    status: 'ACTIVE',
    createdAt: '2026-11-01T00:00:00Z',
    updatedAt: '2026-11-01T00:00:00Z',
  },
  signIn: vi.fn(),
  signOut: vi.fn(),
  updateAccount: vi.fn(),
}

function renderRouted(initialEntry: string, auth: AuthState = signedIn) {
  const router = createMemoryRouter(createRootRoutes(), { initialEntries: [initialEntry] })
  return render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <AuthContext.Provider value={auth}>
        <RouterProvider router={router} />
      </AuthContext.Provider>
    </QueryClientProvider>,
  )
}

describe('rootRouter', () => {
  it('opens the apartment workspace from /', async () => {
    renderRouted('/')
    expect(await screen.findByRole('heading', { name: 'Căn hộ' })).toBeInTheDocument()
  })

  it('opens the temporary absence and residence workspaces', async () => {
    const first = renderRouted('/temporary-absences')
    expect(await screen.findByRole('heading', { name: 'Tạm vắng' })).toBeInTheDocument()
    first.unmount()

    renderRouted('/temporary-residences/new')
    expect(await screen.findByRole('heading', { name: 'Đăng ký tạm trú' })).toBeInTheDocument()
  })

  it('sends anonymous visitors to the login page and keeps /login public', async () => {
    const anonymous: AuthState = { ...signedIn, status: 'anonymous', account: null }
    const first = renderRouted('/people', anonymous)
    expect(await screen.findByRole('heading', { name: 'Đăng nhập BlueMoon' })).toBeInTheDocument()
    first.unmount()

    renderRouted('/login', anonymous)
    expect(await screen.findByRole('heading', { name: 'Đăng nhập BlueMoon' })).toBeInTheDocument()
  })

  it('shows the signed-in account in the shell', async () => {
    renderRouted('/')
    expect(await screen.findByText('Nhân viên Một')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Đăng xuất' })).toBeInTheDocument()
  })

  it('groups navigation by domain and shows Tài khoản only to ACCOUNT_ADMIN', async () => {
    const staffRender = renderRouted('/')
    expect(await screen.findByText('Dân cư & Căn hộ')).toBeInTheDocument()
    expect(screen.getByText('Thu phí & Tài chính')).toBeInTheDocument()
    expect(screen.getByText('Hệ thống')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Tài khoản' })).not.toBeInTheDocument()
    staffRender.unmount()

    const admin: AuthState = {
      ...signedIn,
      account: { ...signedIn.account!, role: 'ACCOUNT_ADMIN' },
    }
    renderRouted('/', admin)
    expect(await screen.findByRole('link', { name: 'Tài khoản' })).toBeInTheDocument()
  })

  it('routes unknown paths to the 404 page', async () => {
    renderRouted('/khong-ton-tai')
    expect(await screen.findByRole('heading', { name: '404' })).toBeInTheDocument()
  })
})
