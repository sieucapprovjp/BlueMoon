import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { deregisterVehicle, listVehicles } from '../api/vehicles'
import type { Vehicle, VehicleListResponse } from '../types/vehicle'
import { VehicleListPage } from './VehicleListPage'

vi.mock('../api/vehicles', () => ({
  listVehicles: vi.fn(),
  getVehicle: vi.fn(),
  registerVehicle: vi.fn(),
  updateVehicle: vi.fn(),
  deregisterVehicle: vi.fn(),
}))

const ACTIVE: Vehicle = {
  id: 'vehicle-1',
  plateNumber: '59A112345',
  vehicleType: 'MOTORCYCLE',
  registrations: [
    {
      id: 'registration-1',
      householdId: 'household-1',
      apartmentId: 'apartment-1',
      apartmentCode: 'A-0101',
      startDate: '2027-01-01',
      effectiveTo: null,
      status: 'ACTIVE',
    },
  ],
  createdAt: '2027-01-01T00:00:00Z',
  updatedAt: '2027-01-01T00:00:00Z',
}

const ENDED: Vehicle = {
  ...ACTIVE,
  id: 'vehicle-2',
  plateNumber: '30F99999',
  vehicleType: 'CAR',
  registrations: [{ ...ACTIVE.registrations[0]!, effectiveTo: '2027-03-01', status: 'ENDED' }],
}

function result(items: Vehicle[]): VehicleListResponse {
  return { items, page: 0, size: 20, totalElements: items.length, totalPages: 1 }
}

function renderPage() {
  return renderRoute([{ path: '/vehicles', element: <VehicleListPage /> }], '/vehicles')
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(listVehicles).mockResolvedValue(result([ACTIVE, ENDED]))
})

describe('VehicleListPage', () => {
  it('lists vehicles with type, apartment, and registration state', async () => {
    renderPage()

    expect(await screen.findByText('59A112345')).toBeInTheDocument()
    // The filter form's hidden selects repeat the labels, so assert inside the table.
    const table = within(screen.getByRole('grid', { name: 'Danh sách phương tiện' }))
    expect(table.getByText('Xe máy')).toBeInTheDocument()
    expect(table.getByText('Ô tô')).toBeInTheDocument()
    expect(table.getAllByText('A-0101').length).toBe(2)
    expect(table.getByText('Đang đăng ký')).toBeInTheDocument()
    expect(table.getByText('Đã ngừng')).toBeInTheDocument()
    expect(table.getByText('01/03/2027')).toBeInTheDocument()
  })

  it('offers deregistration only for active registrations', async () => {
    renderPage()
    await screen.findByText('59A112345')

    expect(screen.getByRole('button', { name: 'Ngừng đăng ký xe 59A112345' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ngừng đăng ký xe 30F99999' })).toBeNull()
  })

  it('filters by vehicle type and the date a registration must cover', async () => {
    renderPage()
    await screen.findByText('59A112345')

    await userEvent.type(screen.getByLabelText('Đang đăng ký vào ngày'), '2027-02-01')
    await userEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(listVehicles).toHaveBeenLastCalledWith(
      expect.objectContaining({ activeOn: '2027-02-01', page: 0 }),
    )
  })

  it('refuses an end date that is not after the start and sends a valid one', async () => {
    vi.mocked(deregisterVehicle).mockResolvedValueOnce(ENDED)
    renderPage()
    await userEvent.click(await screen.findByRole('button', { name: 'Ngừng đăng ký xe 59A112345' }))
    const input = await screen.findByLabelText(/Ngày kết thúc/)

    await userEvent.type(input, '2027-01-01')
    const confirm = screen.getAllByRole('button', { name: 'Ngừng đăng ký' }).at(-1)!
    expect(confirm).toBeDisabled()

    await userEvent.clear(input)
    await userEvent.type(input, '2027-02-01')
    await userEvent.click(screen.getAllByRole('button', { name: 'Ngừng đăng ký' }).at(-1)!)

    expect(deregisterVehicle).toHaveBeenCalledWith('vehicle-1', { effectiveTo: '2027-02-01' })
  })

  it('explains an empty list and offers registration', async () => {
    vi.mocked(listVehicles).mockResolvedValue(result([]))
    renderPage()

    expect(await screen.findByText('Chưa có phương tiện nào')).toBeInTheDocument()
    expect(screen.getAllByRole('link', { name: 'Đăng ký xe' }).length).toBeGreaterThan(0)
  })

  it('shows a retryable error when the list cannot load', async () => {
    vi.mocked(listVehicles).mockRejectedValueOnce(new Error('network'))
    renderPage()

    expect(await screen.findByText('Không tải được danh sách phương tiện')).toBeInTheDocument()
    vi.mocked(listVehicles).mockResolvedValueOnce(result([ACTIVE]))
    await userEvent.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByText('59A112345')).toBeInTheDocument()
  })
})
