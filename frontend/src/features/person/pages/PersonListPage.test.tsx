import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { listPeople } from '../api/people'
import type { Person, PersonListResponse } from '../types/person'
import { PersonListPage } from './PersonListPage'

vi.mock('../api/people', () => ({
  listPeople: vi.fn(),
  getPerson: vi.fn(),
  createPerson: vi.fn(),
  updatePerson: vi.fn(),
  archivePerson: vi.fn(),
  restorePerson: vi.fn(),
}))

const mockedList = vi.mocked(listPeople)

function person(overrides: Partial<Person> = {}): Person {
  return {
    id: 'person-1',
    fullName: 'Nguyen Van A',
    createdAt: '2026-11-22T00:00:00Z',
    updatedAt: '2026-11-22T00:00:00Z',
    ...overrides,
  }
}

function page(
  items: Person[],
  overrides: Partial<PersonListResponse['page']> = {},
): PersonListResponse {
  return {
    items,
    page: { page: 0, size: 20, totalElements: items.length, totalPages: 1, ...overrides },
  }
}

function renderList() {
  return renderRoute(
    [
      { path: '/people', element: <PersonListPage /> },
      { path: '/people/new', element: <h1>Thêm cư dân</h1> },
    ],
    '/people',
  )
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('PersonListPage', () => {
  it('renders the person rows from the contract payload', async () => {
    mockedList.mockResolvedValueOnce(
      page([
        person(),
        person({ id: 'person-2', fullName: 'Tran Thi B', archivedAt: '2026-11-22T01:00:00Z' }),
      ]),
    )

    renderList()

    expect(await screen.findByText('Nguyen Van A')).toBeInTheDocument()
    expect(screen.getByText('Tran Thi B')).toBeInTheDocument()
    expect(screen.getByText('Đang hoạt động')).toBeInTheDocument()
    expect(screen.getByText('Đã lưu trữ')).toBeInTheDocument()
    // Active persons expose the archive action; archived ones expose the restore action.
    expect(screen.getByRole('button', { name: 'Lưu trữ cư dân Nguyen Van A' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Khôi phục cư dân Tran Thi B' })).toBeInTheDocument()
  })

  it('shows an empty state when no person matches', async () => {
    mockedList.mockResolvedValueOnce(page([]))

    renderList()

    expect(await screen.findByText('Chưa có cư dân nào')).toBeInTheDocument()
    expect(screen.getByText('Bắt đầu bằng việc thêm cư dân đầu tiên.')).toBeInTheDocument()
  })

  it('reports a load failure and retries on demand', async () => {
    mockedList.mockRejectedValueOnce(new Error('boom')).mockResolvedValueOnce(page([person()]))

    renderList()

    expect(await screen.findByText('Không tải được danh sách cư dân')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByText('Nguyen Van A')).toBeInTheDocument()
    expect(mockedList).toHaveBeenCalledTimes(2)
  })

  it('applies the name filter and resets to the first page', async () => {
    mockedList.mockResolvedValue(page([person()], { page: 1, totalPages: 3 }))

    renderList()
    await screen.findByText('Nguyen Van A')
    await userEvent.click(screen.getByRole('button', { name: 'Sau' }))
    expect(mockedList).toHaveBeenLastCalledWith({ page: 1, size: 20 })

    await userEvent.type(screen.getByLabelText('Tìm theo tên'), 'nguyen')
    await userEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(mockedList).toHaveBeenLastCalledWith({ page: 0, size: 20, q: 'nguyen' })
  })

  it('shows empty state with filter message when active filters return no results', async () => {
    mockedList.mockResolvedValueOnce(page([person()])).mockResolvedValueOnce(page([]))

    renderList()
    await screen.findByText('Nguyen Van A')

    await userEvent.type(screen.getByLabelText('Tìm theo tên'), 'xyz')
    await userEvent.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(
      await screen.findByText('Không tìm thấy cư dân phù hợp với bộ lọc hiện tại.'),
    ).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Xóa lọc' })).toBeInTheDocument()
  })
})
