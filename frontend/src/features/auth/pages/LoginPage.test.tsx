import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { AuthContext, type AuthState } from '../authContext'
import { LoginPage } from './LoginPage'

function renderLogin(auth: Partial<AuthState> = {}) {
  const state: AuthState = {
    status: 'anonymous',
    account: null,
    signIn: vi.fn().mockResolvedValue(undefined),
    signOut: vi.fn(),
    updateAccount: vi.fn(),
    ...auth,
  }
  const router = createMemoryRouter(
    [
      { path: '/login', element: <LoginPage /> },
      { path: '/', element: <p>Trang chủ</p> },
    ],
    { initialEntries: ['/login'] },
  )
  render(
    <AuthContext.Provider value={state}>
      <RouterProvider router={router} />
    </AuthContext.Provider>,
  )
  return state
}

describe('LoginPage', () => {
  it('requires both fields before calling the API', async () => {
    const state = renderLogin()
    await userEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))
    expect(await screen.findByText('Vui lòng nhập email.')).toBeInTheDocument()
    expect(state.signIn).not.toHaveBeenCalled()
  })

  it('signs in and leaves the login page', async () => {
    const state = renderLogin()
    await userEvent.type(screen.getByLabelText('Email'), 'staff@example.com')
    await userEvent.type(screen.getByLabelText('Mật khẩu'), 'Passw0rdOK')
    await userEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))
    await waitFor(() =>
      expect(state.signIn).toHaveBeenCalledWith('staff@example.com', 'Passw0rdOK'),
    )
    expect(await screen.findByText('Trang chủ')).toBeInTheDocument()
  })

  it('lets the user fix a validation error and submit again', async () => {
    const state = renderLogin()
    await userEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))
    expect(await screen.findByText('Vui lòng nhập email.')).toBeInTheDocument()

    await userEvent.type(screen.getByLabelText('Email'), 'staff@example.com')
    await userEvent.type(screen.getByLabelText('Mật khẩu'), 'Passw0rdOK')
    await userEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))

    await waitFor(() => expect(state.signIn).toHaveBeenCalledTimes(1))
  })

  it('shows a neutral message for bad credentials', async () => {
    renderLogin({
      signIn: vi.fn().mockRejectedValue({
        isAxiosError: true,
        response: { status: 401, data: { error: { code: 'UNAUTHENTICATED' } } },
      }),
    })
    await userEvent.type(screen.getByLabelText('Email'), 'staff@example.com')
    await userEvent.type(screen.getByLabelText('Mật khẩu'), 'wrong')
    await userEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }))
    expect(await screen.findByText('Email hoặc mật khẩu không đúng.')).toBeInTheDocument()
  })
})
