import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { listPeople } from '@/features/person/api/people'
import { renderRoute } from '@/test/renderRoute'
import {
  closeHousehold,
  createHousehold,
  getHousehold,
  listHouseholdHeadHistory,
  listHouseholds,
} from '../api/households'
import { householdRoutes } from '../routes'
import type { Household, HouseholdDetail } from '../types/household'
import { getHouseholdResidentAccount } from '@/features/resident-account/api'

vi.mock('../api/households', () => ({
  listHouseholds: vi.fn(),
  getHousehold: vi.fn(),
  createHousehold: vi.fn(),
  addHouseholdMember: vi.fn(),
  endHouseholdMember: vi.fn(),
  listHouseholdHeadHistory: vi.fn(),
  transferHouseholdHead: vi.fn(),
  closeHousehold: vi.fn(),
}))
vi.mock('@/features/person/api/people', () => ({ listPeople: vi.fn(), getPerson: vi.fn() }))
vi.mock('@/features/resident-account/api', () => ({
  getHouseholdResidentAccount: vi.fn(),
  inviteHouseholdRepresentative: vi.fn(),
}))

const ID = '019ac400-0000-7000-8000-000000000002'

const household: Household = {
  id: ID,
  status: 'ACTIVE',
  currentHead: { termId: 't1', personId: 'p1', fullName: 'Tran Thi B', startDate: '2026-10-01' },
  currentOccupancy: {
    occupancyId: 'o1',
    apartmentId: 'a1',
    apartmentCode: 'A-0101',
    occupancyType: 'OWNER_OCCUPIED',
    startDate: '2026-10-01',
  },
  activeMemberCount: 2,
  createdAt: '2026-10-01T00:00:00Z',
  updatedAt: '2026-10-01T00:00:00Z',
}

const detail: HouseholdDetail = {
  ...household,
  members: [
    {
      id: 'm1',
      householdId: ID,
      personId: 'p1',
      fullName: 'Tran Thi B',
      isCurrentHead: true,
      startDate: '2026-10-01',
      createdAt: '2026-10-01T00:00:00Z',
    },
    {
      id: 'm2',
      householdId: ID,
      personId: 'p2',
      fullName: 'Le Van C',
      isCurrentHead: false,
      startDate: '2026-10-05',
      createdAt: '2026-10-05T00:00:00Z',
    },
  ],
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(listHouseholds).mockResolvedValue({
    items: [household],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
  })
  vi.mocked(getHousehold).mockResolvedValue(detail)
  vi.mocked(listHouseholdHeadHistory).mockResolvedValue([])
  vi.mocked(getHouseholdResidentAccount).mockResolvedValue({
    householdId: ID,
    representativeName: 'Tran Thi B',
    email: 'head@example.invalid',
    status: 'NOT_INVITED',
  })
  vi.mocked(listPeople).mockResolvedValue({
    items: [
      {
        id: 'p1',
        fullName: 'Tran Thi B',
        createdAt: '2026-11-01T00:00:00Z',
        updatedAt: '2026-11-01T00:00:00Z',
      },
    ],
    page: { page: 0, size: 20, totalElements: 1, totalPages: 1 },
  })
})

describe('household pages', () => {
  it('lists households with head, apartment and a detail link', async () => {
    renderRoute(householdRoutes, '/households')

    expect(await screen.findByText('Tran Thi B')).toBeInTheDocument()
    expect(screen.getByText('A-0101')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Chi tiết' })).toHaveAttribute(
      'href',
      `/households/${ID}`,
    )
  })

  it('shows a retryable error when the list fails', async () => {
    vi.mocked(listHouseholds).mockRejectedValueOnce(new Error('boom'))

    renderRoute(householdRoutes, '/households')

    expect(await screen.findByText('Không tải được danh sách hộ gia đình')).toBeVisible()
    await userEvent.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByText('A-0101')).toBeInTheDocument()
  })

  it('does not create a household without a head and start date', async () => {
    renderRoute(householdRoutes, '/households/new')

    await userEvent.click(await screen.findByRole('button', { name: 'Tạo hộ gia đình' }))

    expect(await screen.findByText('Vui lòng chọn chủ hộ.')).toBeInTheDocument()
    expect(screen.getByText('Vui lòng chọn ngày bắt đầu.')).toBeInTheDocument()
    expect(createHousehold).not.toHaveBeenCalled()
  })

  it('lets the user fix the missing fields and submit again', async () => {
    vi.mocked(createHousehold).mockResolvedValue(detail)
    renderRoute(householdRoutes, '/households/new')

    await userEvent.click(await screen.findByRole('button', { name: 'Tạo hộ gia đình' }))
    expect(await screen.findByText('Vui lòng chọn ngày bắt đầu.')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: /Chủ hộ/ }))
    await userEvent.click(await screen.findByRole('option', { name: 'Tran Thi B' }))
    await userEvent.click(screen.getByLabelText('Ngày bắt đầu'))
    await userEvent.paste('2026-10-01')
    await userEvent.click(screen.getByRole('button', { name: 'Tạo hộ gia đình' }))

    await waitFor(() => expect(createHousehold).toHaveBeenCalledTimes(1))
  })

  it('creates a household and opens its detail page', async () => {
    vi.mocked(createHousehold).mockResolvedValue(detail)
    renderRoute(householdRoutes, '/households/new')

    await userEvent.click(await screen.findByRole('button', { name: /Chủ hộ/ }))
    await userEvent.click(await screen.findByRole('option', { name: 'Tran Thi B' }))
    await userEvent.click(screen.getByLabelText('Ngày bắt đầu'))
    await userEvent.paste('2026-10-01')
    await userEvent.click(screen.getByRole('button', { name: 'Tạo hộ gia đình' }))

    await waitFor(() =>
      expect(createHousehold).toHaveBeenCalledWith({
        headPersonId: 'p1',
        startDate: '2026-10-01',
      }),
    )
    expect(await screen.findByRole('heading', { name: 'Hộ của Tran Thi B' })).toBeInTheDocument()
  })

  it('shows members and closes the household with a reason', async () => {
    vi.mocked(closeHousehold).mockResolvedValue({ ...detail, status: 'CLOSED' })
    renderRoute(householdRoutes, `/households/${ID}`)

    expect(await screen.findByText('Le Van C')).toBeInTheDocument()
    expect(
      await screen.findByRole('heading', { name: 'Tài khoản đại diện hộ' }),
    ).toBeInTheDocument()
    expect(
      await screen.findByRole('button', { name: 'Gửi lời mời tài khoản cư dân' }),
    ).toBeInTheDocument()
    expect(screen.getByText('Chủ hộ')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Đóng hộ' }))
    const dialog = await screen.findByRole('dialog', { name: 'Đóng hộ gia đình' })
    await userEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận đóng hộ' }))
    expect(await within(dialog).findByText('Vui lòng nhập lý do đóng hộ.')).toBeInTheDocument()
    expect(closeHousehold).not.toHaveBeenCalled()

    await userEvent.click(within(dialog).getByLabelText('Lý do đóng hộ'))
    await userEvent.paste('Chuyển đi')
    await userEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận đóng hộ' }))

    await waitFor(() => expect(closeHousehold).toHaveBeenCalledWith(ID, 'Chuyển đi'))
  })

  it('only offers management actions on active households', async () => {
    vi.mocked(getHousehold).mockResolvedValue({ ...detail, status: 'CLOSED', closeReason: 'x' })
    renderRoute(householdRoutes, `/households/${ID}`)

    expect(await screen.findByText('Le Van C')).toBeInTheDocument()
    expect(
      await screen.findByText('Chỉ có thể mời tài khoản cư dân cho hộ đang hoạt động.'),
    ).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Đóng hộ' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Thêm thành viên' })).not.toBeInTheDocument()
  })

  it('explains why an active household without a current head cannot be invited', async () => {
    vi.mocked(getHousehold).mockResolvedValue({ ...detail, currentHead: undefined })
    renderRoute(householdRoutes, `/households/${ID}`)

    expect(
      await screen.findByText('Hộ chưa có chủ hộ hiện tại nên chưa thể gửi lời mời cư dân.'),
    ).toBeInTheDocument()
  })
})
