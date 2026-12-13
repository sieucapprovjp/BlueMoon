import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { requestPasswordReset, resetPassword } from '../api/auth'
import { ForgotPasswordPage } from './ForgotPasswordPage'
import { ResetPasswordPage } from './ResetPasswordPage'

vi.mock('../api/auth', () => ({ requestPasswordReset: vi.fn(), resetPassword: vi.fn() }))

function renderAt(entry: string) {
  const router = createMemoryRouter(
    [
      { path: '/forgot-password', element: <ForgotPasswordPage /> },
      { path: '/reset-password', element: <ResetPasswordPage /> },
      { path: '/login', element: <p>Màn hình đăng nhập</p> },
    ],
    { initialEntries: [entry] },
  )
  render(<RouterProvider router={router} />)
}

beforeEach(() => {
  vi.mocked(requestPasswordReset).mockReset()
  vi.mocked(resetPassword).mockReset()
})

describe('ForgotPasswordPage', () => {
  it('requires an email before calling the API', async () => {
    renderAt('/forgot-password')
    await userEvent.click(screen.getByRole('button', { name: 'Gửi liên kết đặt lại' }))
    expect(await screen.findByText('Vui lòng nhập email.')).toBeInTheDocument()
    expect(requestPasswordReset).not.toHaveBeenCalled()
  })

  it('shows the same neutral confirmation on success and on failure', async () => {
    vi.mocked(requestPasswordReset).mockResolvedValueOnce(undefined)
    renderAt('/forgot-password')
    await userEvent.type(screen.getByLabelText('Email'), 'who@example.com')
    await userEvent.click(screen.getByRole('button', { name: 'Gửi liên kết đặt lại' }))
    expect(await screen.findByText(/Nếu email này thuộc một tài khoản/)).toBeInTheDocument()
    expect(requestPasswordReset).toHaveBeenCalledWith('who@example.com')
  })

  it('does not reveal a server failure', async () => {
    vi.mocked(requestPasswordReset).mockRejectedValueOnce(new Error('boom'))
    renderAt('/forgot-password')
    await userEvent.type(screen.getByLabelText('Email'), 'who@example.com')
    await userEvent.click(screen.getByRole('button', { name: 'Gửi liên kết đặt lại' }))
    expect(await screen.findByText(/Nếu email này thuộc một tài khoản/)).toBeInTheDocument()
  })
})

describe('ResetPasswordPage', () => {
  async function submit(password: string) {
    await userEvent.type(screen.getByLabelText('Mật khẩu mới'), password)
    await userEvent.type(screen.getByLabelText('Nhập lại mật khẩu'), password)
    await userEvent.click(screen.getByRole('button', { name: 'Đặt lại mật khẩu' }))
  }

  it('rejects a link without a token', () => {
    renderAt('/reset-password')
    expect(screen.getByText('Liên kết đặt lại không hợp lệ')).toBeInTheDocument()
  })

  it('checks the password policy before calling the API', async () => {
    renderAt('/reset-password?token=t1')
    await submit('weak')
    expect(await screen.findAllByText(/Tối thiểu 8 ký tự/)).not.toHaveLength(0)
    expect(resetPassword).not.toHaveBeenCalled()
  })

  it('resets the password and returns to the login page', async () => {
    vi.mocked(resetPassword).mockResolvedValue({} as never)
    renderAt('/reset-password?token=t1')
    await submit('Passw0rdOK')
    await waitFor(() => expect(resetPassword).toHaveBeenCalledWith('t1', 'Passw0rdOK'))
    expect(await screen.findByText('Màn hình đăng nhập')).toBeInTheDocument()
  })

  it('explains an invalid, expired or used link', async () => {
    vi.mocked(resetPassword).mockRejectedValue({
      isAxiosError: true,
      response: { status: 401, data: { error: { code: 'UNAUTHENTICATED' } } },
    })
    renderAt('/reset-password?token=t1')
    await submit('Passw0rdOK')
    expect(await screen.findByText(/đã hết hạn hoặc đã được sử dụng/)).toBeInTheDocument()
  })
})
