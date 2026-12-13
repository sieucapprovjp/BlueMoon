import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { activateAccount } from '../api/auth'
import { ActivatePage } from './ActivatePage'

vi.mock('../api/auth', () => ({ activateAccount: vi.fn() }))

function renderActivate(entry: string) {
  const router = createMemoryRouter(
    [
      { path: '/activate', element: <ActivatePage /> },
      { path: '/login', element: <p>Màn hình đăng nhập</p> },
    ],
    { initialEntries: [entry] },
  )
  render(<RouterProvider router={router} />)
}

async function fillPasswords(password: string, confirmation = password) {
  await userEvent.type(screen.getByLabelText('Mật khẩu mới'), password)
  await userEvent.type(screen.getByLabelText('Nhập lại mật khẩu'), confirmation)
  await userEvent.click(screen.getByRole('button', { name: 'Kích hoạt' }))
}

describe('ActivatePage', () => {
  beforeEach(() => {
    vi.mocked(activateAccount).mockReset()
  })

  it('rejects links without an account id and token', () => {
    renderActivate('/activate')
    expect(screen.getByText('Liên kết kích hoạt không hợp lệ')).toBeInTheDocument()
  })

  it('validates the password policy before calling the API', async () => {
    renderActivate('/activate?accountId=a1&token=t1')
    await fillPasswords('weak')
    expect(await screen.findAllByText(/Tối thiểu 8 ký tự/)).not.toHaveLength(0)
    expect(activateAccount).not.toHaveBeenCalled()
  })

  it('lets the user fix a weak password and submit again', async () => {
    vi.mocked(activateAccount).mockResolvedValue({} as never)
    renderActivate('/activate?accountId=a1&token=t1')
    await fillPasswords('weak')
    expect(await screen.findAllByText(/Tối thiểu 8 ký tự/)).not.toHaveLength(0)

    await userEvent.clear(screen.getByLabelText('Mật khẩu mới'))
    await userEvent.clear(screen.getByLabelText('Nhập lại mật khẩu'))
    await fillPasswords('Passw0rdOK')

    await waitFor(() => expect(activateAccount).toHaveBeenCalledTimes(1))
  })

  it('activates and returns to the login page', async () => {
    vi.mocked(activateAccount).mockResolvedValue({} as never)
    renderActivate('/activate?accountId=a1&token=t1')
    await fillPasswords('Passw0rdOK')
    await waitFor(() => expect(activateAccount).toHaveBeenCalledWith('a1', 't1', 'Passw0rdOK'))
    expect(await screen.findByText('Màn hình đăng nhập')).toBeInTheDocument()
  })

  it('explains an invalid or expired link', async () => {
    vi.mocked(activateAccount).mockRejectedValue({
      isAxiosError: true,
      response: { status: 401, data: { error: { code: 'UNAUTHENTICATED' } } },
    })
    renderActivate('/activate?accountId=a1&token=t1')
    await fillPasswords('Passw0rdOK')
    expect(await screen.findByText(/đã hết hạn hoặc đã được sử dụng/)).toBeInTheDocument()
  })
})
