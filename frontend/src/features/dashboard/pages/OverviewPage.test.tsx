import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  getContributionStatistics,
  getMandatoryFeeStatistics,
  getParkingFeeStatistics,
  getUtilityChargeStatistics,
} from '@/features/statistics/api/statistics'
import { currentYearToDateRange } from '@/features/statistics/yearToDate'
import { AuthContext, type AuthState } from '@/features/auth/authContext'
import { OverviewPage } from './OverviewPage'

vi.mock('@/features/statistics/api/statistics', () => ({
  getMandatoryFeeStatistics: vi.fn(),
  getParkingFeeStatistics: vi.fn(),
  getUtilityChargeStatistics: vi.fn(),
  getContributionStatistics: vi.fn(),
}))

const auth: AuthState = {
  status: 'authenticated',
  account: {
    id: '019ac400-0000-7000-8000-0000000000a1',
    email: 'staff@example.com',
    fullName: 'Nhân viên Một',
    role: 'STAFF',
    status: 'ACTIVE',
    createdAt: '2026-11-01T00:00:00Z',
    updatedAt: '2026-11-01T00:00:00Z',
  },
  signIn: vi.fn(),
  signOut: vi.fn(),
  updateAccount: vi.fn(),
}

function renderOverview() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })
  return render(
    <QueryClientProvider client={queryClient}>
      <AuthContext.Provider value={auth}>
        <MemoryRouter>
          <OverviewPage />
        </MemoryRouter>
      </AuthContext.Provider>
    </QueryClientProvider>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(getMandatoryFeeStatistics).mockResolvedValue({
    items: [],
    totals: { amountDue: 10, netCollected: 7, outstanding: 3, collectionRate: 0.7 },
  })
  vi.mocked(getParkingFeeStatistics).mockResolvedValue({
    items: [],
    totals: { amountDue: 20, netCollected: 15, outstanding: 5, collectionRate: 0.75 },
  })
  vi.mocked(getUtilityChargeStatistics).mockResolvedValue({
    items: [],
    totals: { amountDue: 30, netCollected: 25, outstanding: 5, collectionRate: 0.83 },
  })
  vi.mocked(getContributionStatistics).mockResolvedValue({
    items: [],
    totalNetAmount: 35,
    totalReceiptCount: 1,
  })
})

describe('OverviewPage', () => {
  it('shows live figures from the year-to-date statistics APIs', async () => {
    renderOverview()

    expect(await screen.findByText('Phí bắt buộc đã thu')).toBeInTheDocument()
    expect(screen.getByText('Phí gửi xe đã thu')).toBeInTheDocument()
    expect(screen.getByText('Phí tiện ích đã thu')).toBeInTheDocument()
    expect(screen.getByText('Đóng góp tự nguyện')).toBeInTheDocument()
    expect(await screen.findByText('7 đ')).toBeInTheDocument()

    const range = currentYearToDateRange()
    expect(getMandatoryFeeStatistics).toHaveBeenCalledWith({
      monthFrom: range.monthFrom,
      monthTo: range.monthTo,
    })
    expect(getParkingFeeStatistics).toHaveBeenCalledWith({
      monthFrom: range.monthFrom,
      monthTo: range.monthTo,
    })
    expect(getUtilityChargeStatistics).toHaveBeenCalledWith({
      monthFrom: range.monthFrom,
      monthTo: range.monthTo,
    })
    expect(getContributionStatistics).toHaveBeenCalledWith({
      paidFrom: range.paidFrom,
      paidTo: range.paidTo,
    })
  })

  it('shows loading and retryable error states for unavailable statistics', async () => {
    vi.mocked(getMandatoryFeeStatistics).mockImplementation(() => new Promise(() => {}))
    vi.mocked(getParkingFeeStatistics).mockRejectedValue(new Error('Mạng không khả dụng'))
    renderOverview()

    expect(screen.getByRole('status', { name: 'Đang tải phí bắt buộc đã thu' })).toBeInTheDocument()
    expect(await screen.findByText('Không tải được thống kê phí gửi xe')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
  })
})
