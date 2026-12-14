import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { closeParkingRate, listParkingRates } from '../api/parkingFee'
import type { ParkingRate, ParkingRateListResponse } from '../types/parkingFee'
import { ParkingRatesPage } from './ParkingRatesPage'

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

const OPEN: ParkingRate = {
  id: 'rate-1',
  feeCode: 'MOTORCYCLE_PARKING',
  rateVndPerVehicle: 70000,
  effectiveFrom: '2027-01-01',
  createdAt: '2027-01-01T00:00:00Z',
  updatedAt: '2027-01-01T00:00:00Z',
}
const CLOSED: ParkingRate = {
  ...OPEN,
  id: 'rate-0',
  rateVndPerVehicle: 60000,
  effectiveFrom: '2026-01-01',
  effectiveTo: '2027-01-01',
}

function result(items: ParkingRate[]): ParkingRateListResponse {
  return { items, page: 0, size: 20, totalElements: items.length, totalPages: 1 }
}

function renderPage() {
  return renderRoute([{ path: '/parking-rates', element: <ParkingRatesPage /> }], '/parking-rates')
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(listParkingRates).mockResolvedValue(result([OPEN, CLOSED]))
})

describe('ParkingRatesPage', () => {
  it('lists configured rates, showing closed ones without a close action', async () => {
    renderPage()

    expect(await screen.findByText('70.000 đ')).toBeInTheDocument()
    expect(screen.getByText('60.000 đ')).toBeInTheDocument()
    expect(screen.getByText('Đã đóng')).toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: /^Đóng mức phí/ })).toHaveLength(1)
  })

  it('closes an open-ended rate with a first-of-month end', async () => {
    vi.mocked(closeParkingRate).mockResolvedValueOnce({ ...OPEN, effectiveTo: '2027-06-01' })
    renderPage()
    await userEvent.click(
      await screen.findByRole('button', { name: 'Đóng mức phí Phí gửi xe máy' }),
    )
    await userEvent.type(await screen.findByLabelText(/Tháng kết thúc/), '2027-06-01')
    await userEvent.click(screen.getAllByRole('button', { name: 'Đóng mức phí' }).at(-1)!)

    expect(closeParkingRate).toHaveBeenCalledWith('rate-1', { effectiveTo: '2027-06-01' })
  })

  it('tells the owner that no default price exists when nothing is configured', async () => {
    vi.mocked(listParkingRates).mockResolvedValue(result([]))
    renderPage()

    expect(await screen.findByText('Chưa có mức phí gửi xe nào')).toBeInTheDocument()
  })

  it('shows a retryable error', async () => {
    vi.mocked(listParkingRates).mockRejectedValueOnce(new Error('network'))
    renderPage()

    expect(await screen.findByText('Không tải được mức phí gửi xe')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
  })
})
