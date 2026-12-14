import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { listMandatoryCharges } from '@/features/billing/api/billing'
import type { MandatoryCharge } from '@/features/billing/types/billing'
import { listParkingCharges } from '@/features/parking-fee/api/parkingFee'
import type { ParkingCharge } from '@/features/parking-fee/types/parkingFee'
import { listPeople } from '@/features/person/api/people'
import { listUtilityCharges } from '@/features/utility-charge/api/utilityCharge'
import type { UtilityCharge } from '@/features/utility-charge/types/utilityCharge'
import { PaymentReceiptForm } from './PaymentReceiptForm'

vi.mock('@/features/billing/api/billing', () => ({
  listMandatoryCharges: vi.fn(),
  previewBillingCycle: vi.fn(),
  listBillingCycles: vi.fn(),
  confirmBillingCycle: vi.fn(),
}))
vi.mock('@/features/parking-fee/api/parkingFee', () => ({ listParkingCharges: vi.fn() }))
vi.mock('@/features/utility-charge/api/utilityCharge', () => ({ listUtilityCharges: vi.fn() }))
vi.mock('@/features/person/api/people', () => ({ listPeople: vi.fn(), getPerson: vi.fn() }))

const CHARGE: MandatoryCharge = {
  id: 'charge-1',
  billingCycleId: 'cycle-1',
  billingMonth: '2027-01-01',
  dueDate: '2027-01-31',
  apartmentId: 'apartment-1',
  apartmentCode: 'A-0101',
  ownerPersonId: 'person-1',
  feeRateId: 'rate-1',
  feeCode: 'SERVICE_FEE',
  areaSquareMeters: 60,
  rateVndPerSquareMeter: 7000,
  amountDue: 420000,
  lifecycleStatus: 'ACTIVE',
  paymentStatus: 'PARTIALLY_PAID',
  paidAmount: 100000,
  outstandingAmount: 320000,
  createdAt: '2027-01-01T00:00:00Z',
}

const PARKING: ParkingCharge = {
  id: 'parking-1',
  billingCycleId: 'cycle-1',
  billingMonth: '2027-01-01',
  dueDate: '2027-01-31',
  vehicleRegistrationId: 'reg-1',
  plateNumber: '59A112345',
  householdId: 'household-1',
  apartmentId: 'apartment-1',
  apartmentCode: 'A-0101',
  ownerPersonId: 'person-1',
  vehicleFeeRateId: 'vrate-1',
  feeCode: 'MOTORCYCLE_PARKING',
  rateVndPerVehicle: 70000,
  amountDue: 70000,
  lifecycleStatus: 'ACTIVE',
  paymentStatus: 'UNPAID',
  paidAmount: 0,
  outstandingAmount: 70000,
  createdAt: '2027-01-01T00:00:00Z',
}

const UTILITY: UtilityCharge = {
  id: 'utility-1',
  utilityNoticeId: 'notice-1',
  apartmentId: 'apartment-1',
  apartmentCode: 'A-0101',
  ownerPersonId: 'person-1',
  utilityType: 'ELECTRICITY',
  serviceMonth: '2027-01-01',
  provider: 'EVN',
  dueDate: '2027-02-10',
  amountDue: 850000,
  lifecycleStatus: 'ACTIVE',
  paymentStatus: 'UNPAID',
  paidAmount: 0,
  outstandingAmount: 850000,
  createdAt: '2027-02-01T00:00:00Z',
}

function renderForm(onSubmit = vi.fn()) {
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter>
        <PaymentReceiptForm
          initialMonth="2027-01-01"
          isSubmitting={false}
          serverError={null}
          onSubmit={onSubmit}
        />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return onSubmit
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(listParkingCharges).mockResolvedValue({
    items: [PARKING],
    page: 0,
    size: 10,
    totalElements: 1,
    totalPages: 1,
  })
  vi.mocked(listUtilityCharges).mockResolvedValue({
    items: [UTILITY],
    page: 0,
    size: 10,
    totalElements: 1,
    totalPages: 1,
  })
  vi.mocked(listPeople).mockResolvedValue({
    items: [],
    page: { page: 0, size: 20, totalElements: 0, totalPages: 0 },
  })
  vi.mocked(listMandatoryCharges).mockResolvedValue({
    items: [CHARGE, { ...CHARGE, id: 'charge-2', outstandingAmount: 0, paymentStatus: 'PAID' }],
    page: 0,
    size: 10,
    totalElements: 2,
    totalPages: 1,
  })
})

describe('PaymentReceiptForm', () => {
  it('lists only collectable charges and rejects an empty receipt', async () => {
    const onSubmit = renderForm()

    expect(
      await screen.findByRole('button', { name: 'Thêm A-0101 SERVICE_FEE' }),
    ).toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: /^Thêm A-0101/ })).toHaveLength(1)

    await userEvent.click(screen.getByLabelText(/Người nộp tiền/))
    await userEvent.paste('Nguyen Van A')
    await userEvent.click(screen.getByRole('button', { name: 'Lập phiếu thu' }))
    expect(await screen.findByText('Thêm ít nhất một khoản phí vào phiếu thu.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('adds a line pre-filled with the outstanding balance and submits one allocation', async () => {
    const onSubmit = renderForm()

    await userEvent.click(await screen.findByRole('button', { name: 'Thêm A-0101 SERVICE_FEE' }))
    expect(await screen.findByText(/Tổng phiếu thu:/)).toHaveTextContent('320.000')
    expect(screen.getByRole('button', { name: 'Thêm A-0101 SERVICE_FEE' })).toBeDisabled()

    await userEvent.click(screen.getByLabelText(/Người nộp tiền/))
    await userEvent.paste('Nguyen Van A')
    await userEvent.click(screen.getByRole('button', { name: 'Lập phiếu thu' }))

    expect(onSubmit).toHaveBeenCalledWith({
      totalAmount: 320000,
      paymentMethod: 'CASH',
      payerName: 'Nguyen Van A',
      allocations: [{ mandatoryChargeId: 'charge-1', amount: 320000 }],
    })
  })

  it('blocks a line that exceeds the outstanding balance', async () => {
    const onSubmit = renderForm()
    await userEvent.click(await screen.findByRole('button', { name: 'Thêm A-0101 SERVICE_FEE' }))

    const amount = screen.getByRole('textbox', { name: /Số tiền thu A-0101/ })
    await userEvent.clear(amount)
    await userEvent.paste('999999')
    await userEvent.click(screen.getByLabelText(/Người nộp tiền/))
    await userEvent.paste('Nguyen Van A')
    await userEvent.click(screen.getByRole('button', { name: 'Lập phiếu thu' }))

    expect(
      await screen.findByText('Không được thu vượt số còn lại của khoản phí.'),
    ).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  async function chooseFamily(name: string) {
    await userEvent.click(screen.getByRole('button', { name: /Loại khoản phí/ }))
    await userEvent.click(await screen.findByRole('option', { name }))
  }

  it('does not load parking or utility charges until their family is chosen', async () => {
    renderForm()
    await screen.findByRole('button', { name: 'Thêm A-0101 SERVICE_FEE' })

    expect(listParkingCharges).not.toHaveBeenCalled()
    expect(listUtilityCharges).not.toHaveBeenCalled()
  })

  it('collects one mandatory, one parking and one utility charge on a single receipt', async () => {
    const onSubmit = renderForm()
    await userEvent.click(await screen.findByRole('button', { name: 'Thêm A-0101 SERVICE_FEE' }))

    await chooseFamily('Phí gửi xe')
    await userEvent.click(await screen.findByRole('button', { name: 'Thêm A-0101 59A112345' }))

    await chooseFamily('Phí tiện ích (điện, nước, internet)')
    await userEvent.click(await screen.findByRole('button', { name: 'Thêm A-0101 Điện' }))

    expect(await screen.findByText(/Tổng phiếu thu:/)).toHaveTextContent('1.240.000')
    await userEvent.click(screen.getByLabelText(/Người nộp tiền/))
    await userEvent.paste('Nguyen Van A')
    await userEvent.click(screen.getByRole('button', { name: 'Lập phiếu thu' }))

    expect(onSubmit).toHaveBeenCalledWith({
      totalAmount: 1240000,
      paymentMethod: 'CASH',
      payerName: 'Nguyen Van A',
      allocations: [
        { mandatoryChargeId: 'charge-1', amount: 320000 },
        { parkingChargeId: 'parking-1', amount: 70000 },
        { utilityChargeId: 'utility-1', amount: 850000 },
      ],
    })
  })

  it('shows an error state for a failing parking list', async () => {
    vi.mocked(listParkingCharges).mockRejectedValueOnce(new Error('network'))
    renderForm()
    await chooseFamily('Phí gửi xe')

    expect(await screen.findByText('Không tải được phí gửi xe')).toBeInTheDocument()
  })
})
