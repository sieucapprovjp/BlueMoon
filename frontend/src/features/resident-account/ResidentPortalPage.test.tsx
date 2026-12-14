import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { getResidentCharges, getResidentPortal } from './api'
import { ResidentPortalPage } from './ResidentPortalPage'
import type { ResidentCharges, ResidentPortal } from './types'

vi.mock('./api', () => ({ getResidentPortal: vi.fn(), getResidentCharges: vi.fn() }))

const PORTAL: ResidentPortal = {
  householdId: 'household-1',
  representativeName: 'Tran Thi B',
  apartmentCode: 'A-0101',
  occupancyType: 'OWNER_OCCUPIED',
  members: [{ id: 'person-1', fullName: 'Tran Thi B', currentHead: true }],
  mandatoryFees: [],
  contributions: [],
}

const CHARGES: ResidentCharges = {
  householdId: 'household-1',
  parkingCharges: [
    {
      chargeFamily: 'PARKING',
      serviceMonth: '2027-02-01',
      apartmentId: 'apartment-1',
      apartmentCode: 'A-0101',
      vehicleType: 'MOTORCYCLE',
      plateNumber: '59A112345',
      amountDue: 70000,
      amountCollected: 20000,
      outstanding: 50000,
      paymentStatus: 'PARTIALLY_PAID',
      informational: true,
    },
  ],
  utilityCharges: [
    {
      chargeFamily: 'UTILITY',
      serviceMonth: '2027-01-01',
      apartmentId: 'apartment-1',
      apartmentCode: 'A-0101',
      utilityType: 'ELECTRICITY',
      provider: 'EVN',
      amountDue: 850000,
      amountCollected: 0,
      outstanding: 850000,
      paymentStatus: 'UNPAID',
      informational: true,
    },
  ],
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
  vi.mocked(getResidentCharges).mockResolvedValue(CHARGES)
})

describe('ResidentPortalPage', () => {
  it('shows read-only parking and utility charges from /resident/charges', async () => {
    renderPage()

    const parking = await screen.findByRole('grid', { name: 'Phí gửi xe của căn hộ' })
    expect(within(parking).getByText(/59A112345/)).toBeInTheDocument()
    expect(within(parking).getByText(/Xe máy/)).toBeInTheDocument()
    expect(within(parking).getByText('Đã thu một phần')).toBeInTheDocument()

    const utility = await screen.findByRole('grid', { name: 'Điện, nước, Internet của căn hộ' })
    expect(within(utility).getByText(/Điện/)).toBeInTheDocument()
    expect(within(utility).getByText(/EVN/)).toBeInTheDocument()
    expect(within(utility).getByText('Chưa thu')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /thanh toán|thu tiền/i })).not.toBeInTheDocument()
  })

  it('shows empty messages when nothing has been billed', async () => {
    vi.mocked(getResidentCharges).mockResolvedValue({
      householdId: 'household-1',
      parkingCharges: [],
      utilityCharges: [],
    })
    renderPage()

    expect(await screen.findByText('Chưa có phí gửi xe cho căn hộ.')).toBeInTheDocument()
    expect(screen.getByText('Chưa có khoản tiện ích cho căn hộ.')).toBeInTheDocument()
  })

  it('keeps the household page usable and offers a retry when charges fail to load', async () => {
    vi.mocked(getResidentCharges).mockRejectedValueOnce(new Error('boom'))
    renderPage()

    expect(await screen.findByText('Không tải được phí gửi xe và tiện ích')).toBeInTheDocument()
    expect(screen.getByText('Hộ gia đình của Tran Thi B')).toBeInTheDocument()

    await userEvent.click(screen.getAllByRole('button', { name: 'Thử lại' })[0]!)
    await waitFor(() => expect(getResidentCharges).toHaveBeenCalledTimes(2))
    expect(await screen.findByRole('grid', { name: 'Phí gửi xe của căn hộ' })).toBeInTheDocument()
  })
})
