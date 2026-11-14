import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { listApartments } from '../api/apartments'
import type { Apartment, ApartmentListResponse } from '../types/apartment'
import { ApartmentListPage } from './ApartmentListPage'

vi.mock('../api/apartments', () => ({
  listApartments: vi.fn(),
  getApartment: vi.fn(),
  createApartment: vi.fn(),
  updateApartment: vi.fn(),
  retireApartment: vi.fn(),
  restoreApartment: vi.fn(),
}))

const mockedList = vi.mocked(listApartments)

function apartment(overrides: Partial<Apartment> = {}): Apartment {
  return {
    id: 'apartment-1',
    code: 'A101',
    floor: 1,
    areaSquareMeters: 75.5,
    createdAt: '2026-10-24T00:00:00Z',
    updatedAt: '2026-10-24T00:00:00Z',
    ...overrides,
  }
}

function page(
  items: Apartment[],
  overrides: Partial<ApartmentListResponse['page']> = {},
): ApartmentListResponse {
  return {
    items,
    page: { page: 0, size: 20, totalElements: items.length, totalPages: 1, ...overrides },
  }
}

function renderList() {
  return renderRoute(
    [
      { path: '/apartments', element: <ApartmentListPage /> },
      { path: '/apartments/new', element: <h1>Thêm căn hộ</h1> },
    ],
    '/apartments',
  )
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('ApartmentListPage', () => {
  it('renders the apartment rows from the contract payload', async () => {
    mockedList.mockResolvedValueOnce(
      page([
        apartment(),
        apartment({ id: 'apartment-2', code: 'B202', floor: 2, retiredAt: '2026-10-24T01:00:00Z' }),
      ]),
    )

    renderList()

    expect(await screen.findByText('A101')).toBeInTheDocument()
    expect(screen.getByText('B202')).toBeInTheDocument()
    expect(screen.getByText('Đang sử dụng')).toBeInTheDocument()
    expect(screen.getByText('Đã ngưng')).toBeInTheDocument()
    // Active apartments omit `retiredAt`, so they must expose the retire
    // action, while retired ones expose the restore action instead.
    expect(screen.getByRole('button', { name: 'Ngưng căn hộ A101' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Khôi phục căn hộ B202' })).toBeInTheDocument()
  })

  it('shows an empty state when no apartment matches', async () => {
    mockedList.mockResolvedValueOnce(page([]))

    renderList()

    expect(await screen.findByText('Chưa có căn hộ nào')).toBeInTheDocument()
    expect(
      screen.getByText('Bắt đầu bằng việc thêm căn hộ đầu tiên của tòa nhà.'),
    ).toBeInTheDocument()
  })

  it('reports a load failure and retries on demand', async () => {
    mockedList.mockRejectedValueOnce(new Error('boom')).mockResolvedValueOnce(page([apartment()]))

    renderList()

    expect(await screen.findByText('Không tải được danh sách căn hộ')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByText('A101')).toBeInTheDocument()
    expect(mockedList).toHaveBeenCalledTimes(2)
  })

  it('applies the code filter and resets to the first page', async () => {
    mockedList.mockResolvedValue(page([apartment()], { page: 1, totalPages: 3 }))

    renderList()
    await screen.findByText('A101')
    await userEvent.click(screen.getByRole('button', { name: 'Sau' }))
    expect(mockedList).toHaveBeenLastCalledWith({ page: 1, size: 20 })

    await userEvent.type(screen.getByLabelText('Mã căn hộ'), 'b2')
    await userEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(mockedList).toHaveBeenLastCalledWith({ page: 0, size: 20, code: 'b2' })
  })

  it('blocks an inverted area range without calling the API again', async () => {
    mockedList.mockResolvedValue(page([apartment()]))

    renderList()
    await screen.findByText('A101')
    expect(mockedList).toHaveBeenCalledTimes(1)

    await userEvent.type(screen.getByLabelText('Diện tích từ (m²)'), '80')
    await userEvent.type(screen.getByLabelText('Diện tích đến (m²)'), '40')
    await userEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(
      await screen.findByText('Diện tích tối thiểu không được lớn hơn diện tích tối đa.'),
    ).toBeInTheDocument()
    expect(mockedList).toHaveBeenCalledTimes(1)
  })
})
