import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/lib/api/client'
import { closeFeeRate, createFeeRate, getFeeRate, listFeeRates } from './feeRates'

vi.mock('@/lib/api/client', () => ({
  apiClient: { get: vi.fn(), post: vi.fn() },
}))

const mockedClient = vi.mocked(apiClient)

beforeEach(() => {
  vi.clearAllMocks()
})

describe('fee rate api', () => {
  it('lists rates with the default sort and only populated filters', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [] } })

    await listFeeRates({ page: 0, size: 20, feeCode: 'SERVICE_FEE' })

    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/fee-rates', {
      params: { page: 0, size: 20, sort: 'effectiveFrom,asc', feeCode: 'SERVICE_FEE' },
    })
  })

  it('passes the effective month filter', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [] } })

    await listFeeRates({ page: 1, size: 10, effectiveMonth: '2027-01-01' })

    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/fee-rates', {
      params: {
        page: 1,
        size: 10,
        sort: 'effectiveFrom,asc',
        effectiveMonth: '2027-01-01',
      },
    })
  })

  it('creates, reads, and closes a rate', async () => {
    const body = {
      feeCode: 'SERVICE_FEE' as const,
      rateVndPerSquareMeter: 8500,
      effectiveFrom: '2027-01-01',
    }
    mockedClient.post.mockResolvedValueOnce({ data: { id: 'rate-1' } })
    await createFeeRate(body)
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/fee-rates', body)

    mockedClient.get.mockResolvedValueOnce({ data: { id: 'rate-1' } })
    await getFeeRate('rate-1')
    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/fee-rates/rate-1')

    mockedClient.post.mockResolvedValueOnce({ data: { id: 'rate-1' } })
    await closeFeeRate('rate-1', { effectiveTo: '2027-07-01' })
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/fee-rates/rate-1/close', {
      effectiveTo: '2027-07-01',
    })
  })
})
