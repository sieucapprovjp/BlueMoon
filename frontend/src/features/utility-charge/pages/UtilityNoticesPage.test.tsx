import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { listUtilityNotices, voidUtilityNotice } from '../api/utilityCharge'
import type { UtilityNotice, UtilityNoticeListResponse } from '../types/utilityCharge'
import { UtilityNoticesPage } from './UtilityNoticesPage'

vi.mock('../api/utilityCharge', () => ({
  listUtilityNotices: vi.fn(),
  getUtilityNotice: vi.fn(),
  createUtilityNotice: vi.fn(),
  voidUtilityNotice: vi.fn(),
  listUtilityCharges: vi.fn(),
  getUtilityCharge: vi.fn(),
}))

const ACTIVE: UtilityNotice = {
  id: 'notice-1',
  apartmentId: 'apartment-1',
  apartmentCode: 'A-0101',
  utilityType: 'ELECTRICITY',
  serviceMonth: '2027-01-01',
  provider: 'EVN',
  providerReference: 'INV-1',
  ownerPersonId: 'person-1',
  amount: 850000,
  readingFrom: 100,
  readingTo: 320,
  lifecycleStatus: 'ACTIVE',
  utilityChargeId: 'charge-1',
  createdAt: '2027-02-01T00:00:00Z',
}
const VOIDED: UtilityNotice = {
  ...ACTIVE,
  id: 'notice-2',
  utilityType: 'INTERNET',
  providerReference: undefined,
  readingFrom: null,
  readingTo: null,
  lifecycleStatus: 'VOID',
}

function result(items: UtilityNotice[]): UtilityNoticeListResponse {
  return { items, page: 0, size: 20, totalElements: items.length, totalPages: 1 }
}

function renderPage() {
  return renderRoute(
    [{ path: '/utility-notices', element: <UtilityNoticesPage /> }],
    '/utility-notices',
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(listUtilityNotices).mockResolvedValue(result([ACTIVE, VOIDED]))
})

describe('UtilityNoticesPage', () => {
  it('lists notices with amount, readings, and provider reference', async () => {
    renderPage()

    const table = within(await screen.findByRole('grid', { name: 'Danh sách thông báo tiện ích' }))
    expect(await table.findByText('100 → 320')).toBeInTheDocument()
    expect(table.getAllByText('850.000 đ')).toHaveLength(2)
    expect(table.getByText('Mã: INV-1')).toBeInTheDocument()
    expect(table.getByText('Đã hủy')).toBeInTheDocument()
  })

  it('voids an active notice only with a reason', async () => {
    vi.mocked(voidUtilityNotice).mockResolvedValueOnce(VOIDED)
    renderPage()
    await userEvent.click(await screen.findByRole('button', { name: 'Hủy thông báo Điện A-0101' }))
    expect(await screen.findByRole('button', { name: 'Hủy thông báo' })).toBeDisabled()

    await userEvent.type(screen.getByLabelText('Lý do'), 'Nhà cung cấp gửi lại thông báo')
    await userEvent.click(screen.getByRole('button', { name: 'Hủy thông báo' }))

    expect(voidUtilityNotice).toHaveBeenCalledWith('notice-1', 'Nhà cung cấp gửi lại thông báo')
  })

  it('links every notice to the replacement form, since an active notice can be replaced atomically', async () => {
    renderPage()
    const voided = await screen.findByRole('link', { name: 'Thay thế thông báo Internet A-0101' })
    const active = screen.getByRole('link', { name: 'Thay thế thông báo Điện A-0101' })

    expect(voided).toHaveAttribute('href', '/utility-notices/new?replaces=notice-2')
    expect(active).toHaveAttribute('href', '/utility-notices/new?replaces=notice-1')
  })

  it('offers voiding only for an active notice', async () => {
    renderPage()
    await screen.findByRole('link', { name: 'Thay thế thông báo Internet A-0101' })

    expect(screen.getByRole('button', { name: 'Hủy thông báo Điện A-0101' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Hủy thông báo Internet A-0101' })).toBeNull()
  })

  it('shows an empty state and a retryable error', async () => {
    vi.mocked(listUtilityNotices).mockResolvedValueOnce(result([]))
    const view = renderPage()
    expect(await screen.findByText('Chưa có thông báo tiện ích nào')).toBeInTheDocument()
    view.unmount()

    vi.mocked(listUtilityNotices).mockRejectedValueOnce(new Error('network'))
    renderPage()
    expect(await screen.findByText('Không tải được thông báo tiện ích')).toBeInTheDocument()
  })
})
