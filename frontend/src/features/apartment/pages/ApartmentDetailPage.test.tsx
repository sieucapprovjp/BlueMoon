import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import * as api from '../api/apartments'
import type { Apartment, ApartmentOwnership } from '../types/apartment'
import { ApartmentDetailPage } from './ApartmentDetailPage'

vi.mock('../api/apartments', () => ({
  listApartments: vi.fn(),
  getApartment: vi.fn(),
  createApartment: vi.fn(),
  updateApartment: vi.fn(),
  retireApartment: vi.fn(),
  restoreApartment: vi.fn(),
  listOwnershipHistory: vi.fn(),
  transferOwner: vi.fn(),
  assignInitialOwner: vi.fn(),
  startOccupancy: vi.fn(),
  endOccupancy: vi.fn(),
  findOwnerCandidates: vi.fn(),
}))

const ownerId = '019ac400-0000-7000-8000-000000000001'
const newOwnerId = '019ac400-0000-7000-8000-000000000002'
const householdId = '019ac400-0000-7000-8000-000000000003'
const occupancyId = '019ac400-0000-7000-8000-000000000004'
const apartment: Apartment = {
  id: 'apt-1',
  code: 'A101',
  floor: 1,
  areaSquareMeters: 75,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
  occupancyStatus: 'VACANT',
  currentOwner: { id: ownerId },
}
const ownership: ApartmentOwnership = {
  id: 'ownership-1',
  apartmentId: 'apt-1',
  ownerId,
  startDate: '2026-01-01',
}
function renderDetail(value = apartment) {
  vi.mocked(api.getApartment).mockResolvedValue(value)
  return renderRoute(
    [{ path: '/apartments/:id', element: <ApartmentDetailPage /> }],
    '/apartments/apt-1',
  )
}
function changeDate(label: string, value: string) {
  fireEvent.change(screen.getByLabelText(label), { target: { value } })
}
beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(api.listOwnershipHistory).mockResolvedValue([ownership])
  vi.mocked(api.findOwnerCandidates).mockResolvedValue([
    {
      id: newOwnerId,
      fullName: 'Nguyễn Văn Mới',
      email: 'owner@example.com',
      nationalId: '123456789012',
    },
  ])
})

describe('ApartmentDetailPage relationships', () => {
  it('shows ownership history and current vacancy', async () => {
    renderDetail()
    expect(await screen.findByRole('heading', { name: 'Căn hộ A101' })).toBeInTheDocument()
    expect(await screen.findByText('2026-01-01')).toBeInTheDocument()
    expect(screen.getByText('Trống')).toBeInTheDocument()
    expect(api.listOwnershipHistory).toHaveBeenCalledWith('apt-1')
  })

  it('transfers ownership through the dialog and refreshes relationship data', async () => {
    vi.mocked(api.transferOwner).mockResolvedValue({
      ...ownership,
      ownerId: newOwnerId,
      startDate: '2026-12-11',
    })
    const { queryClient } = renderDetail()
    const invalidate = vi.spyOn(queryClient, 'invalidateQueries')
    await userEvent.click(await screen.findByRole('button', { name: 'Chuyển nhượng' }))
    await userEvent.click(await screen.findByRole('button', { name: /Chủ sở hữu mới/ }))
    await userEvent.click(await screen.findByRole('option', { name: 'Nguyễn Văn Mới' }))
    changeDate('Ngày hiệu lực', '2026-12-11')
    await userEvent.click(screen.getByRole('button', { name: 'Xác nhận chuyển nhượng' }))
    await waitFor(() =>
      expect(api.transferOwner).toHaveBeenCalledWith('apt-1', {
        newOwnerId,
        effectiveDate: '2026-12-11',
      }),
    )
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['apartment'] })
  })

  it('offers the first owner only while the apartment has no ownership history', async () => {
    vi.mocked(api.listOwnershipHistory).mockResolvedValue([])
    vi.mocked(api.assignInitialOwner).mockResolvedValue({ ...ownership, ownerId: newOwnerId })
    renderDetail({ ...apartment, currentOwner: undefined })
    expect(
      await screen.findByRole('button', { name: 'Gán chủ sở hữu đầu tiên' }),
    ).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Chuyển nhượng' })).not.toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Gán chủ sở hữu đầu tiên' }))
    await userEvent.click(await screen.findByRole('button', { name: /Chủ sở hữu/ }))
    await userEvent.click(await screen.findByRole('option', { name: 'Nguyễn Văn Mới' }))
    changeDate('Ngày bắt đầu sở hữu', '2026-12-01')
    await userEvent.click(screen.getByRole('button', { name: 'Xác nhận chủ sở hữu' }))
    await waitFor(() =>
      expect(api.assignInitialOwner).toHaveBeenCalledWith('apt-1', {
        ownerId: newOwnerId,
        startDate: '2026-12-01',
      }),
    )
  })

  it('assigns a household with the chosen type and date', async () => {
    vi.mocked(api.startOccupancy).mockResolvedValue({
      id: occupancyId,
      apartmentId: 'apt-1',
      householdId,
      occupancyType: 'TENANT',
      startDate: '2026-12-11',
    })
    renderDetail()
    await userEvent.click(await screen.findByRole('button', { name: 'Gán hộ gia đình' }))
    await userEvent.type(screen.getByLabelText('Mã hộ gia đình (UUID)'), householdId)
    await userEvent.click(screen.getByRole('button', { name: /Hình thức cư trú/ }))
    await userEvent.click(await screen.findByRole('option', { name: 'Cho thuê' }))
    changeDate('Ngày bắt đầu cư trú', '2026-12-11')
    await userEvent.click(screen.getByRole('button', { name: 'Xác nhận' }))
    await waitFor(() =>
      expect(api.startOccupancy).toHaveBeenCalledWith('apt-1', {
        householdId,
        occupancyType: 'TENANT',
        startDate: '2026-12-11',
      }),
    )
  })

  it('ends the occupancy identified by apartment details after reload', async () => {
    vi.mocked(api.endOccupancy).mockResolvedValue({
      id: occupancyId,
      apartmentId: 'apt-1',
      householdId,
      occupancyType: 'TENANT',
      startDate: '2026-01-01',
      endDate: '2026-12-11',
    })
    renderDetail({
      ...apartment,
      occupancyStatus: 'TENANT',
      currentHousehold: { id: householdId, occupancyId, occupancyStartDate: '2026-01-01' },
    })
    await userEvent.click(await screen.findByRole('button', { name: 'Kết thúc cư trú' }))
    changeDate('Ngày kết thúc cư trú', '2026-12-11')
    await userEvent.click(screen.getByRole('button', { name: 'Xác nhận' }))
    await waitFor(() =>
      expect(api.endOccupancy).toHaveBeenCalledWith('apt-1', occupancyId, '2026-12-11'),
    )
  })

  it('keeps the ending dialog open and explains a conflict', async () => {
    vi.mocked(api.endOccupancy).mockRejectedValue({
      isAxiosError: true,
      response: { status: 409, data: { error: { code: 'DATA_CONFLICT' } } },
    })
    renderDetail({
      ...apartment,
      occupancyStatus: 'OWNER_OCCUPIED',
      currentHousehold: { id: householdId, occupancyId, occupancyStartDate: '2026-01-01' },
    })
    await userEvent.click(await screen.findByRole('button', { name: 'Kết thúc cư trú' }))
    changeDate('Ngày kết thúc cư trú', '2026-12-11')
    await userEvent.click(screen.getByRole('button', { name: 'Xác nhận' }))
    const dialog = screen.getByRole('dialog')
    expect(
      await within(dialog).findByText('Dữ liệu bị trùng hoặc xung đột với dữ liệu hiện có.'),
    ).toBeInTheDocument()
  })

  it('blocks an empty ending period before making a request', async () => {
    renderDetail({
      ...apartment,
      occupancyStatus: 'TENANT',
      currentHousehold: { id: householdId, occupancyId, occupancyStartDate: '2026-12-11' },
    })
    await userEvent.click(await screen.findByRole('button', { name: 'Kết thúc cư trú' }))
    changeDate('Ngày kết thúc cư trú', '2026-12-11')
    await userEvent.click(screen.getByRole('button', { name: 'Xác nhận' }))
    expect(
      await screen.findByText('Ngày kết thúc phải sau ngày bắt đầu cư trú.'),
    ).toBeInTheDocument()
    expect(api.endOccupancy).not.toHaveBeenCalled()
  })

  it('hides mutations for a retired apartment', async () => {
    renderDetail({ ...apartment, retiredAt: '2026-12-11T00:00:00Z' })
    await screen.findByRole('heading', { name: 'Căn hộ A101' })
    expect(screen.queryByRole('button', { name: 'Chuyển nhượng' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Gán hộ gia đình' })).not.toBeInTheDocument()
  })

  it('retries history loading while preserving apartment details', async () => {
    vi.mocked(api.listOwnershipHistory)
      .mockRejectedValueOnce(new Error('offline'))
      .mockResolvedValueOnce([ownership])
    renderDetail()
    await userEvent.click(await screen.findByRole('button', { name: 'Thử lại lịch sử' }))
    expect(await screen.findByText('Đang mở')).toBeInTheDocument()
    expect(api.listOwnershipHistory).toHaveBeenCalledTimes(2)
  })
})
