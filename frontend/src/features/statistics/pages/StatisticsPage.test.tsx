import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  getContributionStatistics,
  getMandatoryFeeStatistics,
  getParkingFeeStatistics,
  getUtilityChargeStatistics,
} from '../api/statistics'
import { StatisticsPage } from './StatisticsPage'

vi.mock('../api/statistics', () => ({
  getMandatoryFeeStatistics: vi.fn(),
  getContributionStatistics: vi.fn(),
  getParkingFeeStatistics: vi.fn(),
  getUtilityChargeStatistics: vi.fn(),
}))

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(getMandatoryFeeStatistics).mockResolvedValue({
    items: [
      {
        billingMonth: '2027-01-01',
        feeCode: 'SERVICE_FEE',
        chargeCount: 2,
        amountDue: 800000,
        netCollected: 700000,
        outstanding: 100000,
        collectionRate: 0.875,
      },
    ],
    totals: { amountDue: 800000, netCollected: 700000, outstanding: 100000, collectionRate: 0.875 },
  })
  vi.mocked(getParkingFeeStatistics).mockResolvedValue({
    items: [
      {
        billingMonth: '2027-01-01',
        feeCode: 'MOTORCYCLE_PARKING',
        chargeCount: 5,
        amountDue: 350000,
        netCollected: 140000,
        outstanding: 210000,
        collectionRate: 0.4,
      },
    ],
    totals: { amountDue: 350000, netCollected: 140000, outstanding: 210000, collectionRate: 0.4 },
  })
  vi.mocked(getUtilityChargeStatistics).mockResolvedValue({
    items: [
      {
        serviceMonth: '2027-01-01',
        utilityType: 'WATER',
        chargeCount: 3,
        amountDue: 500000,
        netCollected: 300000,
        outstanding: 200000,
        collectionRate: 0.6,
      },
    ],
    totals: { amountDue: 500000, netCollected: 300000, outstanding: 200000, collectionRate: 0.6 },
  })
  vi.mocked(getContributionStatistics).mockResolvedValue({
    items: [
      {
        campaignId: 'c1',
        campaignName: 'Quỹ khuyến học',
        campaignStatus: 'ACTIVE',
        targetAmount: 1000000,
        receiptCount: 3,
        netAmount: 500000,
      },
      {
        campaignId: 'c2',
        campaignName: 'Quỹ không mục tiêu',
        campaignStatus: 'CLOSED',
        receiptCount: 0,
        netAmount: 0,
      },
    ],
    totalNetAmount: 500000,
    totalReceiptCount: 3,
  })
})

describe('StatisticsPage', () => {
  it('shows fee collection and contribution figures with rates', async () => {
    render(
      <QueryClientProvider
        client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
      >
        <StatisticsPage />
      </QueryClientProvider>,
    )

    expect(await screen.findAllByText('87,5%')).not.toHaveLength(0)
    expect(await screen.findByText('Quỹ khuyến học')).toBeInTheDocument()
    expect(screen.getByText('Quỹ không mục tiêu')).toBeInTheDocument()
    expect(screen.getByText('50%')).toBeInTheDocument()
    expect(getMandatoryFeeStatistics).toHaveBeenCalledWith(
      expect.objectContaining({ monthFrom: expect.stringMatching(/-01-01$/) }),
    )
  })

  it('shows parking and utility collection by month and type', async () => {
    render(
      <QueryClientProvider
        client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
      >
        <StatisticsPage />
      </QueryClientProvider>,
    )

    const parking = within(await screen.findByRole('region', { name: 'Thống kê phí gửi xe' }))
    const parkingTable = within(await parking.findByRole('grid'))
    expect(await parkingTable.findByText('Phí gửi xe máy')).toBeInTheDocument()
    expect(parking.getAllByText('350.000 đ').length).toBeGreaterThan(0)
    expect(parking.getAllByText('40%').length).toBeGreaterThan(0)

    const utility = within(screen.getByRole('region', { name: 'Thống kê phí tiện ích' }))
    const utilityTable = within(await utility.findByRole('grid'))
    expect(await utilityTable.findByText('Nước')).toBeInTheDocument()
    expect(utility.getAllByText('60%').length).toBeGreaterThan(0)
    expect(getParkingFeeStatistics).toHaveBeenCalledWith(
      expect.objectContaining({ monthFrom: expect.stringMatching(/-01-01$/) }),
    )
  })

  it('keeps the other panels usable when parking statistics fail', async () => {
    vi.mocked(getParkingFeeStatistics).mockRejectedValue(new Error('network'))
    render(
      <QueryClientProvider
        client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
      >
        <StatisticsPage />
      </QueryClientProvider>,
    )

    expect(await screen.findByText('Không tải được thống kê phí gửi xe')).toBeInTheDocument()
    expect(await screen.findByText('Quỹ khuyến học')).toBeInTheDocument()
  })
})
