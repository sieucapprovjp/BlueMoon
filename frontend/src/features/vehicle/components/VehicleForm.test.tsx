import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { listHouseholds } from '@/features/household/api/households'
import type { ApiError } from '@/lib/api/errors'
import { VehicleForm } from './VehicleForm'

vi.mock('@/features/household/api/households', () => ({
  listHouseholds: vi.fn(),
  getHousehold: vi.fn(),
}))

const HOUSEHOLD = '019ac400-0000-7000-8000-000000000002'

function renderForm(options: { serverError?: ApiError | null; onSubmit?: () => void } = {}) {
  const onSubmit = options.onSubmit ?? vi.fn()
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter>
        <VehicleForm
          today="2027-01-15"
          isSubmitting={false}
          serverError={options.serverError ?? null}
          onSubmit={onSubmit}
        />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return { onSubmit }
}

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
})

describe('VehicleForm', () => {
  it('blocks an empty submission and shows what is missing', async () => {
    const { onSubmit } = renderForm()
    await userEvent.click(screen.getByRole('button', { name: 'Đăng ký xe' }))

    expect(await screen.findByText('Nhập biển số xe.')).toBeInTheDocument()
    expect(screen.getByText('Chọn loại xe.')).toBeInTheDocument()
    expect(screen.getByText('Chọn hộ gia đình đăng ký xe.')).toBeInTheDocument()
    expect(screen.getByText('Chọn ngày bắt đầu đăng ký.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('previews the normalized plate and submits the request', async () => {
    const { onSubmit } = renderForm()
    await fill('Biển số xe', '59a1-123.45')
    expect(screen.getByText('Biển số lưu trữ: 59A112345')).toBeInTheDocument()
    await choose('Loại xe', 'Xe máy')
    await choose('Hộ gia đình đăng ký', 'Tran Thi B · A-0101')
    await fill('Ngày bắt đầu đăng ký', '2027-01-01')
    await userEvent.click(screen.getByRole('button', { name: 'Đăng ký xe' }))

    expect(onSubmit).toHaveBeenCalledWith({
      plateNumber: '59A112345',
      vehicleType: 'MOTORCYCLE',
      householdId: HOUSEHOLD,
      startDate: '2027-01-01',
    })
  })

  it('refuses a start date in the future', async () => {
    const { onSubmit } = renderForm()
    await fill('Biển số xe', '59A112345')
    await choose('Loại xe', 'Ô tô')
    await choose('Hộ gia đình đăng ký', 'Tran Thi B · A-0101')
    await fill('Ngày bắt đầu đăng ký', '2027-02-01')
    await userEvent.click(screen.getByRole('button', { name: 'Đăng ký xe' }))

    expect(await screen.findByText('Ngày bắt đầu không được ở tương lai.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('shows a server error that is not tied to a field', () => {
    renderForm({
      serverError: {
        status: 409,
        code: 'VEHICLE_ALREADY_REGISTERED',
        message: 'Biển số này đã được đăng ký.',
        details: [],
        fieldErrors: {},
      },
    })
    expect(screen.getByText('Biển số này đã được đăng ký.')).toBeInTheDocument()
  })
})
