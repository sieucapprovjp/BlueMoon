import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { PlaceholderPage } from './PlaceholderPage'

// Keep tests deterministic: never touch the real network.
vi.mock('@/lib/api/health', () => ({
  getHealth: vi.fn().mockResolvedValue({ status: 'ok' }),
}))

function renderPage(children: React.ReactNode) {
  return render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter initialEntries={['/']}>{children}</MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('PlaceholderPage', () => {
  it('renders the shell placeholder heading', () => {
    renderPage(<PlaceholderPage />)
    expect(screen.getByRole('heading', { name: 'BlueMoon' })).toBeInTheDocument()
  })

  it('reports backend health through the Axios boundary', async () => {
    const { getHealth } = await import('@/lib/api/health')
    renderPage(<PlaceholderPage />)
    await waitFor(() => {
      expect(screen.getByText('Backend: ok')).toBeInTheDocument()
    })
    expect(getHealth).toHaveBeenCalledTimes(1)
  })
})
