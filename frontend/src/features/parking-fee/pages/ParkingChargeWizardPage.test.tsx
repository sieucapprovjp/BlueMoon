import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { confirmParkingCharges, previewParkingCharges } from '../api/parkingFee'
import type { ParkingBatch, ParkingPreview } from '../types/parkingFee'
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
  billingMonth: '2027-02-01',
  vehicleCount: 2,
  totalAmountDue: 140000,
  warnings: [],
  items: [
    {
      apartmentId: 'apartment-1',
      apartmentCode: 'A-0101',
      ownerPersonId: 'person-1',
      vehicleId: 'vehicle-1',
      vehicleRegistrationId: 'reg-1',
      plateNumber: '59A112345',
      vehicleType: 'MOTORCYCLE',
      feeCode: 'MOTORCYCLE_PARKING',
      rateVndPerVehicle: 70000,
      amountDue: 70000,
    },
    {
      apartmentId: 'apartment-2',
      apartmentCode: 'A-0102',
      ownerPersonId: 'person-2',
      vehicleId: 'vehicle-2',
      vehicleRegistrationId: 'reg-2',
      plateNumber: '59B167890',
      vehicleType: 'MOTORCYCLE',
      feeCode: 'MOTORCYCLE_PARKING',
      rateVndPerVehicle: 70000,
      amountDue: 70000,
    },
  ],
}

const BATCH: ParkingBatch = {
  billingMonth: '2027-02-01',
  chargeCount: 2,
  totalAmountDue: 140000,
  items: [],
}

function apiError(status: number, code: string) {
  return {
    isAxiosError: true,
    response: { status, data: { error: { code, message: 'raw', details: [] } } },
  }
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

  it('previews the vehicles, their rate, and the total before anything is saved', async () => {
    renderPage()
    await startPreview()

    expect(await screen.findByText('59A112345')).toBeInTheDocument()
    expect(screen.getByText('59B167890')).toBeInTheDocument()
    expect(screen.getAllByText('70.000 đ').length).toBeGreaterThanOrEqual(4)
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

  it('previews an apartment without an owner with a warning and disables confirmation', async () => {
    const [owned, withOwner] = PREVIEW.items
    const ownerless = { ...withOwner!, ownerPersonId: undefined }
    vi.mocked(previewParkingCharges).mockResolvedValueOnce({
      ...PREVIEW,
      items: [owned!, ownerless],
      warnings: [
        { code: 'APARTMENT_WITHOUT_OWNER', apartmentId: 'apartment-2', apartmentCode: 'A-0102' },
      ],
    })
    renderPage()
    await startPreview()

    expect(await screen.findByText('Có căn hộ chưa có chủ sở hữu')).toBeInTheDocument()
    expect(
      screen.getByText(/Căn hộ chưa có chủ sở hữu vào ngày đầu tháng: A-0102/),
    ).toBeInTheDocument()
    expect(screen.getByText('59B167890')).toBeInTheDocument()
    expect(screen.getByText('140.000 đ')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Chốt phí gửi xe' })).toBeDisabled()
    expect(confirmParkingCharges).not.toHaveBeenCalled()
  })

  it('shows the server message when confirmation is still rejected for a missing owner', async () => {
    vi.mocked(confirmParkingCharges).mockRejectedValueOnce(apiError(409, 'APARTMENT_WITHOUT_OWNER'))
    renderPage()
    await startPreview()
    await userEvent.click(await screen.findByRole('button', { name: 'Chốt phí gửi xe' }))

    expect(await screen.findByText(/chưa có chủ sở hữu/)).toBeInTheDocument()
  })

  it('explains a missing rate returned by the server', async () => {
    vi.mocked(previewParkingCharges).mockRejectedValueOnce(
      apiError(409, 'VEHICLE_FEE_RATE_MISSING'),
    )
    renderPage()
    await startPreview()

    expect(await screen.findByText('Không tính được phí gửi xe')).toBeInTheDocument()
    expect(screen.getByText(/Chưa cấu hình mức phí gửi xe hiệu lực/)).toBeInTheDocument()
  })

  it('tells the clerk to confirm the mandatory cycle first when it is missing', async () => {
    vi.mocked(confirmParkingCharges).mockRejectedValueOnce(apiError(409, 'BILLING_CYCLE_MISSING'))
    renderPage()
    await startPreview()
    await userEvent.click(await screen.findByRole('button', { name: 'Chốt phí gửi xe' }))

    expect(
      await screen.findByText(/chốt kỳ thu phí bắt buộc của tháng này trước/),
    ).toBeInTheDocument()
    expect(screen.queryByText('Đã chốt phí gửi xe')).toBeNull()
  })

  it('shows a message when no vehicle is registered in the month', async () => {
    vi.mocked(previewParkingCharges).mockResolvedValue({
      billingMonth: '2027-02-01',
      vehicleCount: 0,
      totalAmountDue: 0,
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
