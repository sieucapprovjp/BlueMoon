import { render, screen } from '@testing-library/react'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { RouteErrorPage } from '@/app/pages/RouteErrorPage'
import { lazyPage } from './lazyPage'

function Greeting({ name }: { name: string }) {
  return <p>Xin chào {name}</p>
}

describe('lazyPage', () => {
  it('loads the page on first visit and passes its props', async () => {
    const router = createMemoryRouter(
      [{ path: '/', ...lazyPage(() => Promise.resolve(Greeting), { name: 'BlueMoon' }) }],
      { initialEntries: ['/'] },
    )
    render(<RouterProvider router={router} />)
    expect(await screen.findByText('Xin chào BlueMoon')).toBeInTheDocument()
  })

  it('shows the route error page when the page chunk fails to load', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => undefined)
    const router = createMemoryRouter(
      [
        {
          errorElement: <RouteErrorPage />,
          children: [{ path: '/', ...lazyPage(() => Promise.reject(new Error('chunk failed'))) }],
        },
      ],
      { initialEntries: ['/'] },
    )
    render(<RouterProvider router={router} />)
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được trang')
    expect(screen.getByRole('button', { name: 'Tải lại trang' })).toBeInTheDocument()
    vi.restoreAllMocks()
  })
})
