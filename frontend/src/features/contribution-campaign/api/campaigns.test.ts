import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/lib/api/client'
import {
  activateCampaign,
  cancelCampaign,
  closeCampaign,
  createCampaign,
  getCampaign,
  listCampaigns,
  updateCampaign,
} from './campaigns'

vi.mock('@/lib/api/client', () => ({
  apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn() },
}))

const mockedClient = vi.mocked(apiClient)

beforeEach(() => {
  vi.clearAllMocks()
})

describe('contribution campaign api', () => {
  it('lists campaigns with the default sort and populated filters', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [] } })

    await listCampaigns({
      page: 0,
      size: 20,
      q: 'quỹ',
      status: 'ACTIVE',
      dateFrom: '2027-01-01',
      dateTo: '2027-04-01',
    })

    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/contribution-campaigns', {
      params: {
        page: 0,
        size: 20,
        sort: 'startDate,desc',
        q: 'quỹ',
        status: 'ACTIVE',
        dateFrom: '2027-01-01',
        dateTo: '2027-04-01',
      },
    })
  })

  it('creates, reads, and replaces a campaign', async () => {
    const body = {
      name: 'Quỹ A',
      startDate: '2027-01-01',
      endDate: '2027-03-31',
    }
    mockedClient.post.mockResolvedValueOnce({ data: { id: 'c-1' } })
    await createCampaign(body)
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/contribution-campaigns', body)

    mockedClient.get.mockResolvedValueOnce({ data: { id: 'c-1' } })
    await getCampaign('c-1')
    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/contribution-campaigns/c-1')

    mockedClient.put.mockResolvedValueOnce({ data: { id: 'c-1' } })
    await updateCampaign('c-1', body)
    expect(mockedClient.put).toHaveBeenCalledWith('/api/v1/contribution-campaigns/c-1', body)
  })

  it('calls the lifecycle endpoints', async () => {
    mockedClient.post.mockResolvedValue({ data: { id: 'c-1' } })

    await activateCampaign('c-1')
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/contribution-campaigns/c-1/activate')

    await closeCampaign('c-1')
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/contribution-campaigns/c-1/close')

    await cancelCampaign('c-1')
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/contribution-campaigns/c-1/cancel')
  })
})
