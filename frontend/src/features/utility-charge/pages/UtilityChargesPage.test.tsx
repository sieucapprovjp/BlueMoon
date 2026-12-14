import { screen, within } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { listUtilityCharges } from '../api/utilityCharge'
import type { UtilityCharge, UtilityChargeListResponse } from '../types/utilityCharge'
import { UtilityChargesPage } from './UtilityChargesPage'

vi.mock('../api/utilityCharge', () => ({
  listUtilityNotices: vi.fn(),
  getUtilityNotice: vi.fn(),
  createUtilityNotice: vi.fn(),
  voidUtilityNotice: vi.fn(),
  listUtilityCharges: vi.fn(),
  getUtilityCharge: vi.fn(),
}))

const CHARGE: UtilityCharge = {
  id: 'charge-1',
  utilityNoticeId: 'notice-1',
  apartmentId: 'apartment-1',
  apartmentCode: 'A-0101',
  ownerPersonId: 'person-1',
  utilityType: 'WATER',
  serviceMonth: '2027-01-01',
  provider: 'Cấp nước',
  dueDate: '2027-02-10',
  amountDue: 180000,
  lifecycleStatus: 'ACTIVE',
  paymentStatus: 'UNPAID',
  paidAmount: 0,
  outstandingAmount: 180000,
  createdAt: '2027-02-01T00:00:00Z',
}

function result(items: UtilityCharge[]): UtilityChargeListResponse {
  return { items, page: 0, size: 20, totalElements: items.length, totalPages: 1 }
}

function renderPage() {
  return renderRoute(
    [{ path: '/utility-charges', element: <UtilityChargesPage /> }],
    '/utility-charges',
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(listUtilityCharges).mockResolvedValue(result([CHARGE]))
})

describe('UtilityChargesPage', () => {
  it('lists charges with outstanding amounts', async () => {
    renderPage()

    const table = within(await screen.findByRole('grid', { name: 'Danh sách phí tiện ích' }))
    expect(await table.findByText('Cấp nước')).toBeInTheDocument()
    expect(table.getByText('Nước')).toBeInTheDocument()
    expect(table.getAllByText('180.000 đ')).toHaveLength(2)
    expect(table.getByText('Chưa thu')).toBeInTheDocument()
  })

  it('shows empty and error states', async () => {
    vi.mocked(listUtilityCharges).mockResolvedValueOnce(result([]))
    const view = renderPage()
    expect(await screen.findByText('Không có khoản phí tiện ích nào')).toBeInTheDocument()
    view.unmount()

    vi.mocked(listUtilityCharges).mockRejectedValueOnce(new Error('network'))
    renderPage()
    expect(await screen.findByText('Không tải được phí tiện ích')).toBeInTheDocument()
  })
})
