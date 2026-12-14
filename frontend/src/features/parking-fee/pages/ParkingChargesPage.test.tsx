import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { listParkingCharges, replaceParkingCharge, voidParkingCharge } from '../api/parkingFee'
import type { ParkingCharge, ParkingChargeListResponse } from '../types/parkingFee'
import { ParkingChargesPage } from './ParkingChargesPage'

vi.mock('../api/parkingFee', () => ({
  listParkingRates: vi.fn(),
  createParkingRate: vi.fn(),
  closeParkingRate: vi.fn(),
  previewParkingCharges: vi.fn(),
  confirmParkingCharges: vi.fn(),
  listParkingCharges: vi.fn(),
  voidParkingCharge: vi.fn(),
  replaceParkingCharge: vi.fn(),
}))

const ACTIVE: ParkingCharge = {
  id: 'charge-1',
  billingCycleId: 'cycle-1',
  billingMonth: '2027-02-01',
  dueDate: '2027-02-28',
  apartmentId: 'apartment-1',
  apartmentCode: 'A-0101',
  ownerPersonId: 'person-1',
  vehicleId: 'vehicle-1',
  vehicleRegistrationId: 'reg-1',
  plateNumber: '59A112345',
  vehicleType: 'MOTORCYCLE',
  feeRateId: 'rate-1',
  feeCode: 'MOTORCYCLE_PARKING',
  rateVndPerVehicle: 70000,
  amountDue: 70000,
  lifecycleStatus: 'ACTIVE',
  paymentStatus: 'PARTIALLY_PAID',
  paidAmount: 20000,
  outstandingAmount: 50000,
  createdAt: '2027-02-01T00:00:00Z',
}
const VOIDED: ParkingCharge = {
  ...ACTIVE,
  id: 'charge-2',
  plateNumber: '30F99999',
  lifecycleStatus: 'VOID',
  paymentStatus: 'UNPAID',
  paidAmount: 0,
  outstandingAmount: 70000,
}

function result(items: ParkingCharge[]): ParkingChargeListResponse {
  return { items, page: 0, size: 20, totalElements: items.length, totalPages: 1 }
}

function renderPage() {
  return renderRoute(
    [{ path: '/parking-charges', element: <ParkingChargesPage /> }],
    '/parking-charges',
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(listParkingCharges).mockResolvedValue(result([ACTIVE, VOIDED]))
})

describe('ParkingChargesPage', () => {
  it('lists charges with amounts and collection status', async () => {
    renderPage()

    expect(await screen.findByText('59A112345')).toBeInTheDocument()
    expect(screen.getAllByText('70.000 đ').length).toBeGreaterThan(0)
    expect(screen.getByText('50.000 đ')).toBeInTheDocument()
    const table = within(screen.getByRole('grid', { name: 'Danh sách phí gửi xe' }))
    expect(table.getByText('Thu một phần')).toBeInTheDocument()
    expect(table.getByText('Đã hủy')).toBeInTheDocument()
  })

  it('voids an active charge only with a reason', async () => {
    vi.mocked(voidParkingCharge).mockResolvedValueOnce(VOIDED)
    renderPage()
    await userEvent.click(await screen.findByRole('button', { name: 'Hủy khoản phí xe 59A112345' }))
    const confirm = await screen.findByRole('button', { name: 'Hủy khoản phí' })
    expect(confirm).toBeDisabled()

    await userEvent.type(screen.getByLabelText('Lý do'), '  Nhập sai biển số ')
    await userEvent.click(screen.getByRole('button', { name: 'Hủy khoản phí' }))

    expect(voidParkingCharge).toHaveBeenCalledWith('charge-1', 'Nhập sai biển số')
  })

  it('recreates a voided charge only with a reason and does not offer it for an active one', async () => {
    vi.mocked(replaceParkingCharge).mockResolvedValueOnce({ ...ACTIVE, id: 'charge-3' })
    renderPage()
    await screen.findByText('59A112345')

    expect(screen.queryByRole('button', { name: 'Tạo lại khoản phí xe 59A112345' })).toBeNull()
    await userEvent.click(screen.getByRole('button', { name: 'Tạo lại khoản phí xe 30F99999' }))
    const confirm = await screen.findByRole('button', { name: 'Tạo lại khoản phí' })
    expect(confirm).toBeDisabled()

    await userEvent.type(screen.getByLabelText('Lý do'), ' Đã sửa đăng ký xe ')
    await userEvent.click(screen.getByRole('button', { name: 'Tạo lại khoản phí' }))

    expect(replaceParkingCharge).toHaveBeenCalledWith('charge-2', 'Đã sửa đăng ký xe')
  })

  it('filters by month and shows an empty state', async () => {
    renderPage()
    await screen.findByText('59A112345')
    vi.mocked(listParkingCharges).mockResolvedValue(result([]))

    await userEvent.type(screen.getByLabelText('Tháng thu phí'), '2027-03-01')
    await userEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(await screen.findByText('Không có khoản phí gửi xe nào')).toBeInTheDocument()
    expect(listParkingCharges).toHaveBeenLastCalledWith(
      expect.objectContaining({ billingMonth: '2027-03-01' }),
    )
  })

  it('shows a retryable error', async () => {
    vi.mocked(listParkingCharges).mockRejectedValueOnce(new Error('network'))
    renderPage()

    expect(await screen.findByText('Không tải được phí gửi xe')).toBeInTheDocument()
  })
})
