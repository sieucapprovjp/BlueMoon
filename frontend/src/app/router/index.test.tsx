import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import { createRootRoutes } from './routes'

function renderRouted(initialEntry: string) {
  const router = createMemoryRouter(createRootRoutes(), { initialEntries: [initialEntry] })
  return render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
}

describe('rootRouter', () => {
  it('renders the placeholder page at /', () => {
    renderRouted('/')
    expect(screen.getByRole('heading', { name: 'BlueMoon' })).toBeInTheDocument()
  })

  it('routes unknown paths to the 404 page', () => {
    renderRouted('/khong-ton-tai')
    expect(screen.getByRole('heading', { name: '404' })).toBeInTheDocument()
  })
})
