import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { closeFeeRate, listFeeRates } from '../api/feeRates'
import type { FeeRateListResponse } from '../types/feeRate'
import { FeeRateListPage } from './FeeRateListPage'

vi.mock('../api/feeRates', () => ({
  listFeeRates: vi.fn(),
  getFeeRate: vi.fn(),
  createFeeRate: vi.fn(),
  closeFeeRate: vi.fn(),
}))

const mockedList = vi.mocked(listFeeRates)

function result(overrides: Partial<FeeRateListResponse> = {}): FeeRateListResponse {
  return {
    items: [
      {
        id: 'rate-1',
        feeCode: 'SERVICE_FEE',
        rateVndPerSquareMeter: 8500,
        effectiveFrom: '2027-01-01',
        effectiveTo: '2027-07-01',
        createdAt: '2026-12-12T00:00:00Z',
        updatedAt: '2026-12-12T00:00:00Z',
      },
      {
        id: 'rate-2',
        feeCode: 'MANAGEMENT_FEE',
        rateVndPerSquareMeter: 7200,
        effectiveFrom: '2027-01-01',
        createdAt: '2026-12-12T00:00:00Z',
        updatedAt: '2026-12-12T00:00:00Z',
      },
    ],
    page: 0,
    size: 20,
    totalElements: 2,
    totalPages: 1,
    ...overrides,
  }
}

function renderPage() {
  return renderRoute([{ path: '/fee-rates', element: <FeeRateListPage /> }], '/fee-rates')
}

beforeEach(() => {
  vi.clearAllMocks()
  mockedList.mockResolvedValue(result())
})

describe('FeeRateListPage', () => {
  it('lists rates with labels, prices, and an open-ended period', async () => {
    renderPage()

    expect(await screen.findByText('8.500 đ')).toBeInTheDocument()
    expect(screen.getAllByText('Phí dịch vụ').length).toBeGreaterThan(0)
    expect(screen.getAllByText('Phí quản lý').length).toBeGreaterThan(0)
    expect(screen.getByText('07/2027')).toBeInTheDocument()
    expect(screen.getByText('Không giới hạn')).toBeInTheDocument()
    expect(screen.getByText('Đã đóng')).toBeInTheDocument()
  })

  it('closes an open-ended rate through the confirmation dialog', async () => {
    vi.mocked(closeFeeRate).mockResolvedValueOnce(result().items[1]!)

    renderPage()
    await userEvent.click(await screen.findByRole('button', { name: 'Đóng mức phí Phí quản lý' }))
    await userEvent.type(
      await screen.findByLabelText('Tháng kết thúc (ngày đầu tháng)'),
      '2027-10-01',
    )
    await userEvent.click(screen.getByRole('button', { name: 'Đóng mức phí' }))

    expect(closeFeeRate).toHaveBeenCalledWith('rate-2', { effectiveTo: '2027-10-01' })
  })

  it('does not send a close request for an invalid month', async () => {
    renderPage()
    await userEvent.click(await screen.findByRole('button', { name: 'Đóng mức phí Phí quản lý' }))
    await userEvent.type(
      await screen.findByLabelText('Tháng kết thúc (ngày đầu tháng)'),
      '2027-10-15',
    )
    expect(screen.getByRole('button', { name: 'Đóng mức phí' })).toBeDisabled()
    expect(closeFeeRate).not.toHaveBeenCalled()
  })
})
