import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { confirmParkingCharges, previewParkingCharges } from '../api/parkingFee'
import type { ParkingPreview } from '../types/parkingFee'
import { ParkingChargeWizardPage } from './ParkingChargeWizardPage'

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

const PREVIEW: ParkingPreview = {
  month: '2027-02-01',
  rates: [{ feeCode: 'MOTORCYCLE_PARKING', vehicleFeeRateId: 'rate-1', rateVndPerVehicle: 70000 }],
  totals: [{ feeCode: 'MOTORCYCLE_PARKING', vehicleCount: 2, totalAmount: 140000 }],
  items: [
    {
      vehicleRegistrationId: 'reg-1',
      plateNumber: '59A112345',
      vehicleType: 'MOTORCYCLE',
      householdId: 'household-1',
      apartmentId: 'apartment-1',
      apartmentCode: 'A-0101',
      ownerPersonId: 'person-1',
      feeCode: 'MOTORCYCLE_PARKING',
      vehicleFeeRateId: 'rate-1',
      rateVndPerVehicle: 70000,
      amountDue: 70000,
    },
    {
      vehicleRegistrationId: 'reg-2',
      plateNumber: '59B167890',
      vehicleType: 'MOTORCYCLE',
      householdId: 'household-2',
      apartmentId: 'apartment-2',
      apartmentCode: 'A-0102',
      ownerPersonId: 'person-2',
      feeCode: 'MOTORCYCLE_PARKING',
      vehicleFeeRateId: 'rate-1',
      rateVndPerVehicle: 70000,
      amountDue: 70000,
    },
  ],
  warnings: [],
}

const BATCH = {
  billingCycleId: 'cycle-1',
  billingMonth: '2027-02-01',
  dueDate: '2027-02-28',
  chargeCount: 2,
  totalAmountDue: 140000,
}

function renderPage() {
  return renderRoute(
    [{ path: '/parking-charges/new', element: <ParkingChargeWizardPage /> }],
    '/parking-charges/new',
  )
}

async function startPreview(month = '2027-02-01') {
  await userEvent.click(screen.getByLabelText(/Tháng thu phí/))
  await userEvent.paste(month)
  await userEvent.click(screen.getByRole('button', { name: 'Xem trước phí gửi xe' }))
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(previewParkingCharges).mockResolvedValue(PREVIEW)
})

describe('ParkingChargeWizardPage', () => {
  it('rejects a month that is not the first day without calling the server', async () => {
    renderPage()
    await startPreview('2027-02-10')

    expect(await screen.findByText('Chọn ngày đầu tiên của tháng.')).toBeInTheDocument()
    expect(previewParkingCharges).not.toHaveBeenCalled()
  })

  it('previews rates, totals, and vehicles before anything is saved', async () => {
    renderPage()
    await startPreview()

    expect(await screen.findByText('59A112345')).toBeInTheDocument()
    expect(screen.getByText('Phí gửi xe máy: 70.000 đ/xe')).toBeInTheDocument()
    expect(screen.getByText('140.000 đ')).toBeInTheDocument()
    expect(screen.getByText('2 xe')).toBeInTheDocument()
    expect(previewParkingCharges).toHaveBeenCalledWith('2027-02-01')
    expect(confirmParkingCharges).not.toHaveBeenCalled()
  })

  it('confirms the batch and reports a new confirmation', async () => {
    vi.mocked(confirmParkingCharges).mockResolvedValueOnce({ batch: BATCH, created: true })
    renderPage()
    await startPreview()
    await userEvent.click(await screen.findByRole('button', { name: 'Chốt phí gửi xe' }))

    expect(await screen.findByText('Đã chốt phí gửi xe')).toBeInTheDocument()
    expect(confirmParkingCharges).toHaveBeenCalledWith('2027-02-01')
    expect(screen.getByText(/2 khoản phí/)).toBeInTheDocument()
  })

  it('tells the clerk when the month was already confirmed and nothing was added', async () => {
    vi.mocked(confirmParkingCharges).mockResolvedValueOnce({ batch: BATCH, created: false })
    renderPage()
    await startPreview()
    await userEvent.click(await screen.findByRole('button', { name: 'Chốt phí gửi xe' }))

    expect(await screen.findByText('Phí gửi xe của tháng này đã được chốt')).toBeInTheDocument()
    expect(screen.getByText(/không có khoản nào bị tính hai lần/)).toBeInTheDocument()
  })

  it('blocks confirmation while a vehicle has no owner to bill', async () => {
    vi.mocked(previewParkingCharges).mockResolvedValue({
      ...PREVIEW,
      warnings: [
        {
          code: 'APARTMENT_WITHOUT_OWNER',
          vehicleRegistrationId: 'reg-3',
          plateNumber: '51C100000',
          apartmentCode: 'B-0201',
        },
      ],
    })
    renderPage()
    await startPreview()

    expect(await screen.findByText('Không thể chốt phí gửi xe')).toBeInTheDocument()
    expect(screen.getByText(/51C100000/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Chốt phí gửi xe' })).toBeDisabled()
  })

  it('explains a missing rate returned by the server', async () => {
    vi.mocked(previewParkingCharges).mockRejectedValueOnce({
      isAxiosError: true,
      response: {
        status: 409,
        data: { error: { code: 'PARKING_RATE_MISSING', message: 'raw', details: [] } },
      },
    })
    renderPage()
    await startPreview()

    expect(await screen.findByText('Không tính được phí gửi xe')).toBeInTheDocument()
    expect(screen.getByText(/Chưa cấu hình mức phí gửi xe hiệu lực/)).toBeInTheDocument()
  })

  it('shows a message when no vehicle is registered in the month', async () => {
    vi.mocked(previewParkingCharges).mockResolvedValue({
      month: '2027-02-01',
      rates: [],
      totals: [],
      items: [],
      warnings: [],
    })
    renderPage()
    await startPreview()

    expect(
      await screen.findByText('Không có xe nào còn đăng ký vào ngày đầu tháng này.'),
    ).toBeInTheDocument()
  })
})
