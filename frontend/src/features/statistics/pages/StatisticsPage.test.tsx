import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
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
  vi.mocked(getParkingFeeStatistics).mockResolvedValue({
    items: [
      {
        serviceMonth: '2026-12-01',
        feeCode: 'MOTORCYCLE_PARKING',
        chargeCount: 2,
        amountDue: 140000,
        netCollected: 0,
        outstanding: 140000,
        collectionRate: 0,
      },
      {
        serviceMonth: '2026-12-01',
        feeCode: 'CAR_PARKING',
        chargeCount: 1,
        amountDue: 1200000,
        netCollected: 0,
        outstanding: 1200000,
        collectionRate: 0,
      },
    ],
    totals: { amountDue: 1340000, netCollected: 0, outstanding: 1340000, collectionRate: 0 },
  })
  vi.mocked(getUtilityChargeStatistics).mockResolvedValue({
    items: [
      {
        serviceMonth: '2026-12-01',
        utilityType: 'ELECTRICITY',
        chargeCount: 2,
        amountDue: 1732500,
        netCollected: 875000,
        outstanding: 857500,
        collectionRate: 0.5051,
      },
      {
        serviceMonth: '2026-12-01',
        utilityType: 'WATER',
        chargeCount: 2,
        amountDue: 420000,
        netCollected: 195000,
        outstanding: 225000,
        collectionRate: 0.4643,
      },
      {
        serviceMonth: '2026-12-01',
        utilityType: 'INTERNET',
        chargeCount: 2,
        amountDue: 440000,
        netCollected: 0,
        outstanding: 440000,
        collectionRate: 0,
      },
    ],
    totals: {
      amountDue: 2592500,
      netCollected: 1070000,
      outstanding: 1522500,
      collectionRate: 0.4127,
    },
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
    expect(await screen.findAllByText('Phí gửi xe máy')).toHaveLength(2)
    expect(await screen.findAllByText('Internet')).toHaveLength(2)
    expect(getMandatoryFeeStatistics).toHaveBeenCalledWith(
      expect.objectContaining({ monthFrom: expect.stringMatching(/-01-01$/) }),
    )
  })
})
