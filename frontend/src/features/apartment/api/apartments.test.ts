import { describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/lib/api/client'
import {
  createApartment,
  getApartment,
  listApartments,
  restoreApartment,
  retireApartment,
  updateApartment,
} from './apartments'

vi.mock('@/lib/api/client', () => ({
  apiClient: {
    get: vi.fn(),
    post: vi.fn(),
    patch: vi.fn(),
  },
}))

const mockedClient = vi.mocked(apiClient)

describe('apartment api', () => {
  it('sends pagination, sort and only populated filters', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [], page: { page: 0 } } })

    await listApartments({ page: 1, size: 20, code: ' a1 ', floor: 3, status: 'ACTIVE' })

    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/apartments', {
      params: {
        page: 1,
        size: 20,
        sort: 'code,asc',
        code: 'a1',
        floor: 3,
        status: 'ACTIVE',
      },
    })
  })

  it('omits a blank code filter', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [], page: { page: 0 } } })

    await listApartments({ page: 0, size: 20, code: '   ' })

    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/apartments', {
      params: { page: 0, size: 20, sort: 'code,asc' },
    })
  })

  it('reads one apartment by id', async () => {
    const apartment = { id: 'apartment-1' }
    mockedClient.get.mockResolvedValueOnce({ data: apartment })

    await expect(getApartment('apartment-1')).resolves.toBe(apartment)
    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/apartments/apartment-1')
  })

  it('creates an apartment', async () => {
    const created = { id: 'apartment-2' }
    mockedClient.post.mockResolvedValueOnce({ data: created })
    const body = { code: 'A101', floor: 1, areaSquareMeters: 75.5 }

    await expect(createApartment(body)).resolves.toBe(created)
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/apartments', body)
  })

  it('updates an apartment with PATCH', async () => {
    const updated = { id: 'apartment-1' }
    mockedClient.patch.mockResolvedValueOnce({ data: updated })
    const body = { code: 'A102', floor: 2, areaSquareMeters: 80 }

    await expect(updateApartment('apartment-1', body)).resolves.toBe(updated)
    expect(mockedClient.patch).toHaveBeenCalledWith('/api/v1/apartments/apartment-1', body)
  })

  it('retires an apartment through the documented operation', async () => {
    const retired = { id: 'apartment-1', retiredAt: '2026-10-24T00:00:00Z' }
    mockedClient.post.mockResolvedValueOnce({ data: retired })

    await expect(retireApartment('apartment-1')).resolves.toBe(retired)
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/apartments/apartment-1/retire')
  })

  it('restores a retired apartment through the documented operation', async () => {
    const restored = { id: 'apartment-1' }
    mockedClient.post.mockResolvedValueOnce({ data: restored })

    await expect(restoreApartment('apartment-1')).resolves.toBe(restored)
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/apartments/apartment-1/restore')
  })
})
