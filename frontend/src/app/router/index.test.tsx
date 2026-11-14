import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import { RouterProvider, createMemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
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
  it('opens the apartment workspace from /', async () => {
    renderRouted('/')
    expect(await screen.findByRole('heading', { name: 'Căn hộ' })).toBeInTheDocument()
  })

  it('routes unknown paths to the 404 page', () => {
    renderRouted('/khong-ton-tai')
    expect(screen.getByRole('heading', { name: '404' })).toBeInTheDocument()
  })
})
