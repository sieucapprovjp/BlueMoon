import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { restoreApartment, retireApartment } from '../api/apartments'
import type { Apartment } from '../types/apartment'
import { ApartmentStatusDialog } from './ApartmentStatusDialog'

vi.mock('../api/apartments', () => ({
  listApartments: vi.fn(),
  getApartment: vi.fn(),
  createApartment: vi.fn(),
  updateApartment: vi.fn(),
  retireApartment: vi.fn(),
  restoreApartment: vi.fn(),
}))

const apartment: Apartment = {
  id: 'apartment-1',
  code: 'A101',
  floor: 1,
  areaSquareMeters: 75.5,
  createdAt: '2026-10-24T00:00:00Z',
  updatedAt: '2026-10-24T00:00:00Z',
  retiredAt: null,
}

function renderDialog(action: 'retire' | 'restore') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })

  render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <ApartmentStatusDialog apartment={apartment} action={action} />
      </MemoryRouter>
    </QueryClientProvider>,
  )

  return { queryClient }
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('ApartmentStatusDialog', () => {
  it('asks for confirmation before retiring', async () => {
    renderDialog('retire')

    await userEvent.click(screen.getByRole('button', { name: 'Ngưng căn hộ A101' }))

    expect(
      await screen.findByRole('heading', { name: 'Ngưng sử dụng căn hộ A101?' }),
    ).toBeInTheDocument()
    expect(retireApartment).not.toHaveBeenCalled()
  })

  it('retires the apartment and refreshes the list after confirmation', async () => {
    vi.mocked(retireApartment).mockResolvedValueOnce({
      ...apartment,
      retiredAt: '2026-10-24T02:00:00Z',
    })
    const { queryClient } = renderDialog('retire')
    const invalidate = vi.spyOn(queryClient, 'invalidateQueries')

    await userEvent.click(screen.getByRole('button', { name: 'Ngưng căn hộ A101' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Ngưng sử dụng' }))

    expect(retireApartment).toHaveBeenCalledWith('apartment-1')
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['apartment'] })
  })

  it('asks for confirmation before restoring', async () => {
    renderDialog('restore')

    await userEvent.click(screen.getByRole('button', { name: 'Khôi phục căn hộ A101' }))

    expect(
      await screen.findByRole('heading', { name: 'Khôi phục căn hộ A101?' }),
    ).toBeInTheDocument()
    expect(restoreApartment).not.toHaveBeenCalled()
  })

  it('restores the apartment and refreshes the list after confirmation', async () => {
    vi.mocked(restoreApartment).mockResolvedValueOnce({ ...apartment, retiredAt: null })
    const { queryClient } = renderDialog('restore')
    const invalidate = vi.spyOn(queryClient, 'invalidateQueries')

    await userEvent.click(screen.getByRole('button', { name: 'Khôi phục căn hộ A101' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Khôi phục' }))

    expect(restoreApartment).toHaveBeenCalledWith('apartment-1')
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['apartment'] })
  })

  it('can be cancelled without calling the API', async () => {
    renderDialog('restore')

    await userEvent.click(screen.getByRole('button', { name: 'Khôi phục căn hộ A101' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Hủy' }))

    expect(restoreApartment).not.toHaveBeenCalled()
  })
})
