import { describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/lib/api/client'
import {
  createApartment,
  getApartment,
  listApartments,
  restoreApartment,
  retireApartment,
  updateApartment,
  listOwnershipHistory,
  assignInitialOwner,
  transferOwner,
  startOccupancy,
  endOccupancy,
  findOwnerCandidates,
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

describe('apartment relationship API', () => {
  it('reads ownership history', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: [] })
    await expect(listOwnershipHistory('apt-1')).resolves.toEqual([])
    expect(mockedClient.get).toHaveBeenLastCalledWith('/api/v1/apartments/apt-1/ownership-history')
  })

  it('sends transfer, start, and end requests to their documented paths', async () => {
    const owner = { newOwnerId: 'owner-id', effectiveDate: '2026-12-11' }
    const occupancy = {
      householdId: 'household-id',
      occupancyType: 'TENANT' as const,
      startDate: '2026-12-11',
    }
    mockedClient.post.mockResolvedValue({ data: { id: 'period-1' } })
    await transferOwner('apt-1', owner)
    expect(mockedClient.post).toHaveBeenLastCalledWith(
      '/api/v1/apartments/apt-1/owner-transfer',
      owner,
    )
    await assignInitialOwner('apt-1', { ownerId: 'owner-id', startDate: '2026-12-01' })
    expect(mockedClient.post).toHaveBeenLastCalledWith('/api/v1/apartments/apt-1/initial-owner', {
      ownerId: 'owner-id',
      startDate: '2026-12-01',
    })
    await startOccupancy('apt-1', occupancy)
    expect(mockedClient.post).toHaveBeenLastCalledWith(
      '/api/v1/apartments/apt-1/occupancy',
      occupancy,
    )
    await endOccupancy('apt-1', 'period-1', '2026-12-12')
    expect(mockedClient.post).toHaveBeenLastCalledWith(
      '/api/v1/apartments/apt-1/occupancy/period-1/end',
      { endDate: '2026-12-12' },
    )
  })

  it('sends owner and household list filters', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [] } })
    await listApartments({
      page: 0,
      size: 20,
      ownerId: ' owner-id ',
      householdId: ' household-id ',
    })
    expect(mockedClient.get).toHaveBeenLastCalledWith('/api/v1/apartments', {
      params: {
        page: 0,
        size: 20,
        sort: 'code,asc',
        ownerId: 'owner-id',
        householdId: 'household-id',
      },
    })
  })

  it('looks up owners through the public person contract', async () => {
    mockedClient.get.mockResolvedValueOnce({
      data: { items: [{ id: 'owner-id', fullName: 'Nguyễn Văn A' }] },
    })
    await expect(findOwnerCandidates(' nguyen ')).resolves.toHaveLength(1)
    expect(mockedClient.get).toHaveBeenLastCalledWith('/api/v1/people', {
      params: { page: 0, size: 20, status: 'ACTIVE', q: 'nguyen' },
    })
  })
})
