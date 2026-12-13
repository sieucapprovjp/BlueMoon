import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { listApartments } from '@/features/apartment/api/apartments'
import { listHouseholds } from '@/features/household/api/households'
import { listPeople } from '@/features/person/api/people'
import type { ApiError } from '@/lib/api/errors'
import { TemporaryRecordForm } from './TemporaryRecordForm'

vi.mock('@/features/person/api/people', () => ({ listPeople: vi.fn(), getPerson: vi.fn() }))
vi.mock('@/features/apartment/api/apartments', () => ({
  listApartments: vi.fn(),
  getApartment: vi.fn(),
}))

vi.mock('@/features/household/api/households', () => ({
  listHouseholds: vi.fn(),
  getHousehold: vi.fn(),
}))

const HOUSEHOLD = '019ac400-0000-7000-8000-000000000002'

function renderForm(
  kind: 'absence' | 'residence',
  options: { serverError?: ApiError | null; onSubmit?: (request: unknown) => void } = {},
) {
  const onSubmit = options.onSubmit ?? vi.fn()
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter>
        <TemporaryRecordForm
          kind={kind}
          isSubmitting={false}
          serverError={options.serverError ?? null}
          onSubmit={onSubmit}
        />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return { onSubmit }
}

// Pasting keeps long values (UUIDs, dates) from making these tests time out under load.
async function fill(label: string, value: string) {
  await userEvent.click(screen.getByLabelText(label))
  await userEvent.paste(value)
}

async function choose(triggerName: string, optionName: string) {
  await userEvent.click(screen.getByRole('button', { name: new RegExp(triggerName) }))
  await userEvent.click(await screen.findByRole('option', { name: optionName }))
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
        currentOccupancy: {
          occupancyId: 'occ-1',
          apartmentId: 'apartment-1',
          apartmentCode: 'A-0101',
          occupancyType: 'OWNER_OCCUPIED',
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
  vi.mocked(listPeople).mockResolvedValue({
    items: [
      {
        id: 'person-1',
        fullName: 'Nguyen Van A',
        createdAt: '2026-11-01T00:00:00Z',
        updatedAt: '2026-11-01T00:00:00Z',
      },
    ],
    page: { page: 0, size: 20, totalElements: 1, totalPages: 1 },
  })
  vi.mocked(listApartments).mockResolvedValue({
    items: [
      {
        id: 'apartment-1',
        code: 'A-0101',
        floor: 1,
        areaSquareMeters: 60,
        createdAt: '2026-11-01T00:00:00Z',
        updatedAt: '2026-11-01T00:00:00Z',
      },
    ],
    page: { page: 0, size: 20, totalElements: 1, totalPages: 1 },
  })
})

describe('TemporaryRecordForm', () => {
  it('shows every required-field error and does not submit an empty absence', async () => {
    const { onSubmit } = renderForm('absence')

    await userEvent.click(screen.getByRole('button', { name: 'Đăng ký tạm vắng' }))

    expect(await screen.findByText('Vui lòng chọn cư dân.')).toBeInTheDocument()
    expect(screen.getByText('Vui lòng chọn hộ.')).toBeInTheDocument()
    expect(screen.getByText('Vui lòng chọn ngày bắt đầu.')).toBeInTheDocument()
    expect(screen.getByText('Vui lòng nhập nơi đến.')).toBeInTheDocument()
    expect(screen.getByText('Vui lòng nhập lý do.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('submits a contract absence request with the person chosen from the people module', async () => {
    const { onSubmit } = renderForm('absence')

    await choose('Cư dân', 'Nguyen Van A')
    await choose('Hộ gia đình', 'Tran Thi B · A-0101')
    await fill('Ngày bắt đầu', '2026-11-10')
    await fill('Ngày kết thúc dự kiến', '2026-11-20')
    await fill('Nơi đến', ' Đà Nẵng ')
    await fill('Lý do', 'Thăm gia đình')
    await userEvent.click(screen.getByRole('button', { name: 'Đăng ký tạm vắng' }))

    expect(onSubmit).toHaveBeenCalledWith({
      personId: 'person-1',
      householdId: HOUSEHOLD,
      startDate: '2026-11-10',
      expectedEndDate: '2026-11-20',
      destination: 'Đà Nẵng',
      reason: 'Thăm gia đình',
    })
  })

  it('requires and submits an apartment for a residence', async () => {
    const { onSubmit } = renderForm('residence')

    await choose('Cư dân', 'Nguyen Van A')
    await choose('Hộ gia đình', 'Tran Thi B · A-0101')
    await fill('Ngày bắt đầu', '2026-11-10')
    await fill('Ngày kết thúc dự kiến', '2026-11-20')
    await fill('Nơi ở trước đây', 'Hà Nội')
    await fill('Lý do', 'Công tác')
    await userEvent.click(screen.getByRole('button', { name: 'Đăng ký tạm trú' }))

    expect(await screen.findByText('Vui lòng chọn căn hộ.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()

    await choose('Căn hộ', 'A-0101 · tầng 1')
    await userEvent.click(screen.getByRole('button', { name: 'Đăng ký tạm trú' }))

    expect(onSubmit).toHaveBeenCalledWith({
      personId: 'person-1',
      householdId: HOUSEHOLD,
      apartmentId: 'apartment-1',
      startDate: '2026-11-10',
      expectedEndDate: '2026-11-20',
      previousLocation: 'Hà Nội',
      reason: 'Công tác',
    })
  })

  it('rejects an expected end that is not after the start', async () => {
    const { onSubmit } = renderForm('absence')

    await fill('Ngày bắt đầu', '2026-11-10')
    await fill('Ngày kết thúc dự kiến', '2026-11-10')
    await userEvent.click(screen.getByRole('button', { name: 'Đăng ký tạm vắng' }))

    expect(
      await screen.findByText('Ngày kết thúc dự kiến phải sau ngày bắt đầu.'),
    ).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('maps backend field errors onto their inputs', () => {
    renderForm('absence', {
      serverError: {
        status: 422,
        code: 'VALIDATION_FAILED',
        message: 'Dữ liệu chưa hợp lệ. Vui lòng kiểm tra lại.',
        details: [],
        fieldErrors: { destination: 'Giá trị không hợp lệ.' },
      },
    })

    expect(screen.getByText('Giá trị không hợp lệ.')).toBeInTheDocument()
    expect(screen.queryByText('Dữ liệu chưa hợp lệ. Vui lòng kiểm tra lại.')).toBeNull()
  })

  it('shows non-field backend errors such as an overlap conflict as a form alert', () => {
    renderForm('absence', {
      serverError: {
        status: 409,
        code: 'TEMPORARY_RECORD_OVERLAP',
        message: 'Trùng thời gian.',
        details: [],
        fieldErrors: {},
      },
    })

    expect(screen.getByText('Trùng thời gian.')).toBeInTheDocument()
  })
})
