import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/lib/api/client'
import {
  cancelTemporaryRecord,
  endTemporaryRecord,
  listTemporaryRecords,
  registerTemporaryRecord,
  updateTemporaryRecord,
} from './temporaryRecords'

vi.mock('@/lib/api/client', () => ({
  apiClient: { get: vi.fn(), post: vi.fn(), patch: vi.fn() },
}))

const mockedClient = vi.mocked(apiClient)

beforeEach(() => {
  vi.clearAllMocks()
})

describe('temporary record api', () => {
  it('lists absences with the default sort and only populated filters', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [] } })

    await listTemporaryRecords('absence', {
      page: 2,
      size: 20,
      personId: 'p-1',
      status: 'REGISTERED',
      dateFrom: '2026-11-01',
    })

    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/temporary-absences', {
      params: {
        page: 2,
        size: 20,
        sort: 'startDate,desc',
        personId: 'p-1',
        status: 'REGISTERED',
        dateFrom: '2026-11-01',
      },
    })
  })

  it('lists residences from the residence resource', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [] } })

    await listTemporaryRecords('residence', { page: 0, size: 20, sort: 'createdAt,asc' })

    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/temporary-residences', {
      params: { page: 0, size: 20, sort: 'createdAt,asc' },
    })
  })

  it('registers a record with a POST to the collection', async () => {
    const body = {
      personId: 'p-1',
      householdId: 'h-1',
      startDate: '2026-11-10',
      expectedEndDate: '2026-11-20',
      destination: 'Đà Nẵng',
      reason: 'Thăm gia đình',
    }
    mockedClient.post.mockResolvedValueOnce({ data: { id: 'r-1', ...body } })

    const result = await registerTemporaryRecord('absence', body)

    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/temporary-absences', body)
    expect(result.id).toBe('r-1')
  })

  it('ends and cancels through the action sub-resources', async () => {
    mockedClient.post.mockResolvedValue({ data: {} })

    await endTemporaryRecord('residence', 'r-1', { actualEndDate: '2026-11-15' })
    await cancelTemporaryRecord('absence', 'r-2')

    expect(mockedClient.post).toHaveBeenNthCalledWith(1, '/api/v1/temporary-residences/r-1/end', {
      actualEndDate: '2026-11-15',
    })
    expect(mockedClient.post).toHaveBeenNthCalledWith(2, '/api/v1/temporary-absences/r-2/cancel')
  })

  it('patches only the supplied fields on the record resource', async () => {
    mockedClient.patch.mockResolvedValueOnce({ data: { id: 'a-1' } })
    await updateTemporaryRecord('absence', 'a-1', { reason: 'Đổi lịch' })
    expect(mockedClient.patch).toHaveBeenCalledWith('/api/v1/temporary-absences/a-1', {
      reason: 'Đổi lịch',
    })

    mockedClient.patch.mockResolvedValueOnce({ data: { id: 'r-1' } })
    await updateTemporaryRecord('residence', 'r-1', { previousLocation: 'Hà Nội' })
    expect(mockedClient.patch).toHaveBeenLastCalledWith('/api/v1/temporary-residences/r-1', {
      previousLocation: 'Hà Nội',
    })
  })
})
