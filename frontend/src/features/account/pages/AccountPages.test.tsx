import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { AuthContext, type AuthState } from '@/features/auth/authContext'
import { changeMyPassword, updateMyProfile } from '@/features/auth/api/auth'
import type { Account } from '@/features/auth/types/auth'
import { Outlet } from 'react-router'
import { renderRoute } from '@/test/renderRoute'
import {
  disableStaffAccount,
  issueStaffAccount,
  listAccounts,
  restoreStaffAccount,
  sendReplacementActivationLink,
} from '../api/accounts'
import { accountRoutes } from '../routes'

vi.mock('../api/accounts', () => ({
  listAccounts: vi.fn(),
  issueStaffAccount: vi.fn(),
  sendReplacementActivationLink: vi.fn(),
  disableStaffAccount: vi.fn(),
  restoreStaffAccount: vi.fn(),
}))
vi.mock('@/features/auth/api/auth', () => ({
  updateMyProfile: vi.fn(),
  changeMyPassword: vi.fn(),
}))

function account(overrides: Partial<Account> = {}): Account {
  return {
    id: 'a1',
    email: 'staff@example.com',
    fullName: 'Nhân viên Một',
    role: 'STAFF',
    status: 'ACTIVE',
    createdAt: '2026-12-01T00:00:00Z',
    updatedAt: '2026-12-01T00:00:00Z',
    ...overrides,
  }
}

function renderPage(path: string, who: Account, updateAccount = vi.fn()) {
  const auth: AuthState = {
    status: 'authenticated',
    account: who,
    signIn: vi.fn(),
    signOut: vi.fn(),
    updateAccount,
  }
  return renderRoute(
    [
      {
        element: <AuthProviderOutlet auth={auth} />,
        children: [...accountRoutes, { path: '/', element: <p>Trang chủ</p> }],
      },
    ],
    path,
  )
}

function AuthProviderOutlet({ auth }: { auth: AuthState }) {
  return (
    <AuthContext.Provider value={auth}>
      <Outlet />
    </AuthContext.Provider>
  )
}

const admin = account({ id: 'admin', email: 'admin@example.com', role: 'ACCOUNT_ADMIN' })

function page(items: Account[]) {
  return { items, page: 0, size: 20, totalElements: items.length, totalPages: 1 }
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(listAccounts).mockResolvedValue(
    page([
      admin,
      account({ id: 'p1', email: 'pending@example.com', status: 'PENDING_ACTIVATION' }),
      account({ id: 'a1' }),
      account({ id: 'd1', email: 'off@example.com', status: 'DISABLED' }),
    ]),
  )
})

describe('AccountsPage', () => {
  it('sends staff away from the administrator screen', async () => {
    renderPage('/accounts', account())
    expect(await screen.findByText('Trang chủ')).toBeInTheDocument()
    expect(listAccounts).not.toHaveBeenCalled()
  })

  it('offers only the actions that fit each status', async () => {
    renderPage('/accounts', admin)

    expect(await screen.findByText('pending@example.com')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Mời cư dân từ hộ gia đình' })).toHaveAttribute(
      'href',
      '/households',
    )
    expect(
      screen.getByRole('button', { name: 'Gửi lại liên kết kích hoạt cho pending@example.com' }),
    ).toBeInTheDocument()
    expect(
      screen.getByRole('button', { name: 'Vô hiệu hóa staff@example.com' }),
    ).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Khôi phục off@example.com' })).toBeInTheDocument()
    // The administrator cannot be disabled.
    expect(
      screen.queryByRole('button', { name: 'Vô hiệu hóa admin@example.com' }),
    ).not.toBeInTheDocument()
  })

  it('validates and issues a staff account', async () => {
    vi.mocked(issueStaffAccount).mockResolvedValue({
      ...account({ id: 'n1' }),
      activationEmailSent: true,
    })
    renderPage('/accounts', admin)

    await userEvent.click(await screen.findByRole('button', { name: 'Cấp tài khoản nhân viên' }))
    const dialog = await screen.findByRole('dialog', { name: 'Cấp tài khoản nhân viên' })
    await userEvent.click(within(dialog).getByRole('button', { name: 'Cấp tài khoản' }))
    expect(await within(dialog).findByText('Vui lòng nhập email.')).toBeInTheDocument()
    expect(issueStaffAccount).not.toHaveBeenCalled()

    await userEvent.type(within(dialog).getByLabelText('Email'), 'new@example.com')
    await userEvent.type(within(dialog).getByLabelText('Họ tên'), 'Nhân viên Mới')
    await userEvent.click(within(dialog).getByRole('button', { name: 'Cấp tài khoản' }))

    await waitFor(() =>
      expect(issueStaffAccount).toHaveBeenCalledWith({
        email: 'new@example.com',
        fullName: 'Nhân viên Mới',
      }),
    )
  })

  it('needs a reason to disable and to restore', async () => {
    vi.mocked(disableStaffAccount).mockResolvedValue(account({ status: 'DISABLED' }))
    vi.mocked(restoreStaffAccount).mockResolvedValue(account())
    renderPage('/accounts', admin)

    await userEvent.click(
      await screen.findByRole('button', { name: 'Vô hiệu hóa staff@example.com' }),
    )
    let dialog = await screen.findByRole('dialog', { name: 'Vô hiệu hóa staff@example.com' })
    await userEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận vô hiệu hóa' }))
    expect(await within(dialog).findByText('Vui lòng nhập lý do.')).toBeInTheDocument()
    await userEvent.type(within(dialog).getByLabelText(/Lý do/), 'Nghỉ việc')
    await userEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận vô hiệu hóa' }))
    await waitFor(() => expect(disableStaffAccount).toHaveBeenCalledWith('a1', 'Nghỉ việc'))

    await userEvent.click(await screen.findByRole('button', { name: 'Khôi phục off@example.com' }))
    dialog = await screen.findByRole('dialog', { name: 'Khôi phục off@example.com' })
    await userEvent.type(within(dialog).getByLabelText(/Lý do/), 'Quay lại')
    await userEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận khôi phục' }))
    await waitFor(() => expect(restoreStaffAccount).toHaveBeenCalledWith('d1', 'Quay lại'))
  })

  it('sends a replacement link', async () => {
    vi.mocked(sendReplacementActivationLink).mockResolvedValue({
      ...account({ id: 'p1', status: 'PENDING_ACTIVATION' }),
      activationEmailSent: false,
    })
    renderPage('/accounts', admin)

    await userEvent.click(
      await screen.findByRole('button', {
        name: 'Gửi lại liên kết kích hoạt cho pending@example.com',
      }),
    )
    const dialog = await screen.findByRole('dialog', { name: 'Gửi liên kết kích hoạt mới' })
    await userEvent.click(within(dialog).getByRole('button', { name: 'Gửi liên kết' }))

    await waitFor(() => expect(sendReplacementActivationLink).toHaveBeenCalledWith('p1'))
  })
})

describe('ProfilePage', () => {
  it('saves name and phone and refreshes the cached account', async () => {
    const updated = account({ fullName: 'Tên Mới', phone: '0900' })
    vi.mocked(updateMyProfile).mockResolvedValue(updated)
    const updateAccount = vi.fn()
    renderPage('/account', account(), updateAccount)

    const name = await screen.findByLabelText('Họ tên')
    await userEvent.clear(name)
    await userEvent.type(name, 'Tên Mới')
    await userEvent.type(screen.getByLabelText('Số điện thoại'), '0900')
    await userEvent.click(screen.getByRole('button', { name: 'Lưu thông tin' }))

    await waitFor(() => expect(updateMyProfile).toHaveBeenCalledWith('Tên Mới', '0900'))
    expect(updateAccount).toHaveBeenCalledWith(updated)
  })

  it('checks the new password locally and explains a rejected current password', async () => {
    renderPage('/account', account())
    await screen.findByText('Đổi mật khẩu', { selector: 'h2' })

    await userEvent.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }))
    expect(await screen.findByText('Vui lòng nhập mật khẩu hiện tại.')).toBeInTheDocument()
    expect(changeMyPassword).not.toHaveBeenCalled()

    vi.mocked(changeMyPassword).mockRejectedValue({
      isAxiosError: true,
      response: { status: 422, data: { error: { code: 'VALIDATION_FAILED' } } },
    })
    await userEvent.type(screen.getByLabelText('Mật khẩu hiện tại'), 'wrong')
    await userEvent.type(screen.getByLabelText('Mật khẩu mới'), 'Passw0rdOK')
    await userEvent.type(screen.getByLabelText('Nhập lại mật khẩu mới'), 'Passw0rdOK')
    await userEvent.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }))

    expect(await screen.findByText(/Mật khẩu hiện tại không đúng/)).toBeInTheDocument()
    expect(changeMyPassword).toHaveBeenCalledWith('wrong', 'Passw0rdOK')
  })
})
