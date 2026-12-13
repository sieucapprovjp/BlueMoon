import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { getApartment } from '@/features/apartment/api/apartments'
import { getHousehold, listHouseholds } from '@/features/household/api/households'
import { getPerson, listPeople } from '@/features/person/api/people'
import { listTemporaryRecords } from '../api/temporaryRecords'
import type {
  TemporaryAbsence,
  TemporaryRecordListResponse,
  TemporaryResidence,
} from '../types/temporaryRecord'
import { TemporaryRecordListPage } from './TemporaryRecordListPage'

vi.mock('../api/temporaryRecords', () => ({
  listTemporaryRecords: vi.fn(),
  registerTemporaryRecord: vi.fn(),
  endTemporaryRecord: vi.fn(),
  cancelTemporaryRecord: vi.fn(),
}))
vi.mock('@/features/person/api/people', () => ({
  listPeople: vi.fn(),
  getPerson: vi.fn(),
}))
vi.mock('@/features/apartment/api/apartments', () => ({
  listApartments: vi.fn(),
  getApartment: vi.fn(),
}))

vi.mock('@/features/household/api/households', () => ({
  listHouseholds: vi.fn(),
  getHousehold: vi.fn(),
}))

const mockedList = vi.mocked(listTemporaryRecords)

const HOUSEHOLD = '019ac400-0000-7000-8000-000000000002'

function absence(overrides: Partial<TemporaryAbsence> = {}): TemporaryAbsence {
  return {
    id: 'absence-1',
    personId: 'person-1',
    householdId: HOUSEHOLD,
    startDate: '2026-11-10',
    expectedEndDate: '2026-11-20',
    destination: 'Đà Nẵng',
    reason: 'Thăm gia đình',
    status: 'REGISTERED',
    createdAt: '2026-11-09T07:00:00Z',
    updatedAt: '2026-11-09T07:00:00Z',
    ...overrides,
  }
}

function residence(overrides: Partial<TemporaryResidence> = {}): TemporaryResidence {
  return {
    id: 'residence-1',
    personId: 'person-1',
    householdId: HOUSEHOLD,
    apartmentId: 'apartment-1',
    startDate: '2026-11-10',
    expectedEndDate: '2026-11-20',
    previousLocation: 'Hà Nội',
    reason: 'Công tác',
    status: 'REGISTERED',
    createdAt: '2026-11-09T07:00:00Z',
    updatedAt: '2026-11-09T07:00:00Z',
    ...overrides,
  }
}

function flat<T extends TemporaryAbsence | TemporaryResidence>(
  items: T[],
  overrides: Partial<TemporaryRecordListResponse<T>> = {},
): TemporaryRecordListResponse<T> {
  return { items, page: 0, size: 20, totalElements: items.length, totalPages: 1, ...overrides }
}

// Pasting keeps long values (UUIDs, dates) from making these tests time out under load.
async function fill(label: string, value: string) {
  await userEvent.click(screen.getByLabelText(label))
  await userEvent.paste(value)
}

async function chooseHousehold(optionName: string) {
  await userEvent.click(screen.getByRole('button', { name: /Hộ gia đình/ }))
  await userEvent.click(await screen.findByRole('option', { name: optionName }))
}

function renderList(kind: 'absence' | 'residence') {
  return renderRoute([{ path: '/list', element: <TemporaryRecordListPage kind={kind} /> }], '/list')
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(listHouseholds).mockResolvedValue({
    items: [
      {
        id: HOUSEHOLD,
        status: 'ACTIVE',
        currentHead: {
          termId: 'term-1',
          personId: 'person-9',
          fullName: 'Tran Thi B',
          startDate: '2026-10-01',
        },
        activeMemberCount: 3,
        createdAt: '2026-10-01T00:00:00Z',
        updatedAt: '2026-10-01T00:00:00Z',
      },
    ],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
  })
  vi.mocked(getHousehold).mockResolvedValue({
    id: HOUSEHOLD,
    status: 'ACTIVE',
    activeMemberCount: 3,
    createdAt: '2026-10-01T00:00:00Z',
    updatedAt: '2026-10-01T00:00:00Z',
    members: [],
  })
  vi.mocked(listPeople).mockResolvedValue({
    items: [],
    page: { page: 0, size: 20, totalElements: 0, totalPages: 0 },
  })
  vi.mocked(getPerson).mockResolvedValue({
    id: 'person-1',
    fullName: 'Nguyen Van A',
    createdAt: '2026-11-01T00:00:00Z',
    updatedAt: '2026-11-01T00:00:00Z',
  })
  vi.mocked(getApartment).mockResolvedValue({
    id: 'apartment-1',
    code: 'A-0101',
    floor: 1,
    areaSquareMeters: 60,
    createdAt: '2026-11-01T00:00:00Z',
    updatedAt: '2026-11-01T00:00:00Z',
  })
})

describe('TemporaryRecordListPage', () => {
  it('renders absences from the flat contract payload with resolved person names', async () => {
    mockedList.mockResolvedValueOnce(
      flat([
        absence(),
        absence({
          id: 'absence-2',
          status: 'ENDED',
          actualEndDate: '2026-11-15',
          destination: 'Huế',
        }),
        absence({ id: 'absence-3', status: 'CANCELLED', cancelledAt: '2026-11-09T08:00:00Z' }),
      ]),
    )

    renderList('absence')

    expect((await screen.findAllByText('Nguyen Van A')).length).toBe(3)
    expect(screen.getAllByText('Đà Nẵng')).toHaveLength(2)
    expect(screen.getByText('Huế')).toBeInTheDocument()
    expect(screen.getByText('15/11/2026')).toBeInTheDocument()
    const table = screen.getByRole('grid', { name: 'Danh sách khai báo tạm vắng' })
    expect(within(table).getByText('Đang hiệu lực')).toBeInTheDocument()
    expect(within(table).getByText('Đã kết thúc')).toBeInTheDocument()
    expect(within(table).getByText('Đã hủy')).toBeInTheDocument()
    expect(mockedList).toHaveBeenCalledWith('absence', { page: 0, size: 20 })
  })

  it('offers edit, end and cancel only for registered records', async () => {
    mockedList.mockResolvedValueOnce(
      flat([absence(), absence({ id: 'absence-2', status: 'ENDED', actualEndDate: '2026-11-15' })]),
    )

    renderList('absence')
    await screen.findAllByText('Nguyen Van A')

    expect(screen.getAllByRole('button', { name: /^Sửa khai báo tạm vắng/ })).toHaveLength(1)
    expect(screen.getAllByRole('button', { name: /^Kết thúc khai báo tạm vắng/ })).toHaveLength(1)
    expect(screen.getAllByRole('button', { name: /^Hủy khai báo tạm vắng/ })).toHaveLength(1)
    expect(screen.getAllByRole('button', { name: /^Xem chi tiết/ })).toHaveLength(2)
  })

  it('shows the apartment code for residences', async () => {
    mockedList.mockResolvedValueOnce(flat([residence()]))

    renderList('residence')

    expect(await screen.findByText('A-0101')).toBeInTheDocument()
    expect(screen.getByText('Hà Nội')).toBeInTheDocument()
    expect(mockedList).toHaveBeenCalledWith('residence', { page: 0, size: 20 })
  })

  it('opens a detail dialog with the full record', async () => {
    mockedList.mockResolvedValueOnce(flat([absence()]))

    renderList('absence')
    await userEvent.click(
      await screen.findByRole('button', {
        name: 'Xem chi tiết khai báo tạm vắng của Nguyen Van A',
      }),
    )

    const dialog = await screen.findByRole('dialog', { name: 'Chi tiết khai báo tạm vắng' })
    expect(within(dialog).getByText('Thăm gia đình')).toBeInTheDocument()
    expect(within(dialog).getByText(HOUSEHOLD)).toBeInTheDocument()
  })

  it('shows an empty state with a register action', async () => {
    mockedList.mockResolvedValueOnce(flat([]))

    renderList('residence')

    expect(await screen.findByText('Chưa có khai báo tạm trú nào')).toBeInTheDocument()
    expect(screen.getByText('Bắt đầu bằng việc đăng ký khai báo tạm trú đầu tiên.')).toBeVisible()
  })

  it('reports a load failure and retries on demand', async () => {
    mockedList.mockRejectedValueOnce(new Error('boom')).mockResolvedValueOnce(flat([absence()]))

    renderList('absence')

    expect(await screen.findByText('Không tải được danh sách khai báo tạm vắng')).toBeVisible()
    await userEvent.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByText('Nguyen Van A')).toBeInTheDocument()
    expect(mockedList).toHaveBeenCalledTimes(2)
  })

  it('applies the status filter, resets to the first page and shows the filtered empty state', async () => {
    mockedList.mockResolvedValueOnce(flat([absence()])).mockResolvedValueOnce(flat([]))

    renderList('absence')
    await screen.findByText('Nguyen Van A')

    await chooseHousehold('Tran Thi B · chưa gán căn hộ')
    await fill('Từ ngày', '2026-11-01')
    await userEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(mockedList).toHaveBeenLastCalledWith('absence', {
      page: 0,
      size: 20,
      householdId: HOUSEHOLD,
      dateFrom: '2026-11-01',
    })
    expect(
      await screen.findByText('Không tìm thấy khai báo tạm vắng phù hợp với bộ lọc hiện tại.'),
    ).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Xóa lọc' })).toBeInTheDocument()
  })

  it('pages through results', async () => {
    mockedList.mockResolvedValue(flat([absence()], { page: 0, totalPages: 2, totalElements: 21 }))

    renderList('absence')
    await screen.findByText('Nguyen Van A')
    await userEvent.click(screen.getByRole('button', { name: 'Sau' }))

    expect(mockedList).toHaveBeenLastCalledWith('absence', { page: 1, size: 20 })
  })
})
