import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { listMandatoryCharges } from '@/features/billing/api/billing'
import type { MandatoryCharge } from '@/features/billing/types/billing'
import { listPeople } from '@/features/person/api/people'
import { PaymentReceiptForm } from './PaymentReceiptForm'

vi.mock('@/features/billing/api/billing', () => ({
  listMandatoryCharges: vi.fn(),
  previewBillingCycle: vi.fn(),
  listBillingCycles: vi.fn(),
  confirmBillingCycle: vi.fn(),
}))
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
})
