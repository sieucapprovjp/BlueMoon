import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { getResidentPortal } from './api'
import { ResidentPortalPage } from './ResidentPortalPage'
import type { ResidentPortal } from './types'

vi.mock('./api', () => ({ getResidentPortal: vi.fn() }))

const PORTAL: ResidentPortal = {
  householdId: 'household-1',
  representativeName: 'Tran Thi B',
  apartmentCode: 'A-0101',
  occupancyType: 'OWNER_OCCUPIED',
  members: [{ id: 'person-1', fullName: 'Tran Thi B', currentHead: true }],
  mandatoryFees: [],
  parkingCharges: [
    {
      billingMonth: '2027-02-01',
      dueDate: '2027-02-28',
      plateNumber: '59A112345',
      feeCode: 'MOTORCYCLE_PARKING',
      amountDue: 70000,
      amountCollected: 20000,
      outstanding: 50000,
      settlementStatus: 'PARTIALLY_PAID',
    },
  ],
  utilityCharges: [
    {
      serviceMonth: '2027-01-01',
      dueDate: '2027-02-10',
      utilityType: 'ELECTRICITY',
      provider: 'EVN',
      amountDue: 850000,
      amountCollected: 0,
      outstanding: 850000,
      settlementStatus: 'OVERDUE',
    },
  ],
  contributions: [],
}

function renderPage() {
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <ResidentPortalPage />
    </QueryClientProvider>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(getResidentPortal).mockResolvedValue(PORTAL)
})

describe('ResidentPortalPage', () => {
  it('shows read-only parking and utility charges of the apartment', async () => {
    renderPage()

    const parking = within(await screen.findByRole('grid', { name: 'Phí gửi xe của căn hộ' }))
    expect(parking.getByText('59A112345')).toBeInTheDocument()
    expect(parking.getByText('Phí gửi xe máy')).toBeInTheDocument()
    expect(parking.getByText('Đã thu một phần')).toBeInTheDocument()

    const utility = within(screen.getByRole('grid', { name: 'Phí tiện ích của căn hộ' }))
    expect(utility.getByText('Điện')).toBeInTheDocument()
    expect(utility.getByText('EVN')).toBeInTheDocument()
    expect(utility.getByText('Quá hạn')).toBeInTheDocument()
  })

  it('states when the apartment has no parking or utility charges', async () => {
    vi.mocked(getResidentPortal).mockResolvedValue({
      ...PORTAL,
      parkingCharges: [],
      utilityCharges: [],
    })
    renderPage()

    expect(await screen.findByText('Chưa có phí gửi xe cho căn hộ.')).toBeInTheDocument()
    expect(screen.getByText('Chưa có phí tiện ích cho căn hộ.')).toBeInTheDocument()
  })

  it('shows a retryable error', async () => {
    vi.mocked(getResidentPortal).mockRejectedValueOnce(new Error('network'))
    renderPage()

    expect(await screen.findByText('Không tải được thông tin hộ gia đình')).toBeInTheDocument()
  })
})
