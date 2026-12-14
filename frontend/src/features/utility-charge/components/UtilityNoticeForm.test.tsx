import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { listApartments } from '@/features/apartment/api/apartments'
import type { UtilityNotice } from '../types/utilityCharge'
import { UtilityNoticeForm } from './UtilityNoticeForm'

vi.mock('@/features/apartment/api/apartments', () => ({
  listApartments: vi.fn(),
  getApartment: vi.fn(),
}))

const REPLACED: UtilityNotice = {
  id: 'notice-0',
  apartmentId: 'apartment-1',
  apartmentCode: 'A-0101',
  utilityType: 'ELECTRICITY',
  serviceMonth: '2027-01-01',
  provider: 'EVN',
  ownerPersonId: 'person-1',
  amount: 850000,
  readingFrom: 100,
  readingTo: 220,
  lifecycleStatus: 'ACTIVE',
  utilityChargeId: 'charge-0',
  createdAt: '2027-02-01T00:00:00Z',
}

function renderForm(onSubmit = vi.fn(), replaces?: UtilityNotice) {
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter>
        <UtilityNoticeForm
          isSubmitting={false}
          serverError={null}
          onSubmit={onSubmit}
          {...(replaces
            ? {
                replaces,
                initial: {
                  apartmentId: replaces.apartmentId,
                  utilityType: replaces.utilityType,
                  serviceMonth: replaces.serviceMonth,
                  provider: replaces.provider,
                  amount: replaces.amount,
                  readingFrom: replaces.readingFrom ?? undefined,
                  readingTo: replaces.readingTo ?? undefined,
                },
              }
            : {})}
        />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return onSubmit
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
  vi.mocked(listApartments).mockResolvedValue({
    items: [
      {
        id: 'apartment-1',
        code: 'A-0101',
        floor: 1,
        areaSquareMeters: 60,
        createdAt: '2026-10-01T00:00:00Z',
        updatedAt: '2026-10-01T00:00:00Z',
      },
    ],
    page: { page: 0, size: 20, totalElements: 1, totalPages: 1 },
  })
})

describe('UtilityNoticeForm', () => {
  it('blocks an empty submission', async () => {
    const onSubmit = renderForm()
    await userEvent.click(screen.getByRole('button', { name: 'Ghi thông báo' }))

    expect(await screen.findByText('Chọn căn hộ.')).toBeInTheDocument()
    expect(screen.getByText('Chọn loại tiện ích.')).toBeInTheDocument()
    expect(screen.getByText('Nhập tên nhà cung cấp.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('shows meter readings for electricity but not for internet', async () => {
    renderForm()
    expect(screen.queryByLabelText(/Chỉ số đầu/)).toBeNull()

    await choose('Loại tiện ích', 'Điện')
    expect(screen.getByLabelText(/Chỉ số đầu/)).toBeInTheDocument()

    await choose('Loại tiện ích', 'Internet')
    expect(screen.queryByLabelText(/Chỉ số đầu/)).toBeNull()
  })

  it('submits the amount exactly as typed from the notice', async () => {
    const onSubmit = renderForm()
    await choose('Căn hộ', 'A-0101 · tầng 1')
    await choose('Loại tiện ích', 'Internet')
    await fill('Tháng sử dụng dịch vụ (ngày đầu tháng)', '2027-01-01')
    await fill('Nhà cung cấp', 'FPT')
    await fill('Số tiền theo thông báo (VND)', '220000')
    await userEvent.click(screen.getByRole('button', { name: 'Ghi thông báo' }))

    expect(onSubmit).toHaveBeenCalledWith(
      {
        apartmentId: 'apartment-1',
        utilityType: 'INTERNET',
        serviceMonth: '2027-01-01',
        provider: 'FPT',
        amount: 220000,
      },
      undefined,
    )
  })

  it('requires both meter readings for electricity before submitting', async () => {
    const onSubmit = renderForm()
    await choose('Căn hộ', 'A-0101 · tầng 1')
    await choose('Loại tiện ích', 'Điện')
    await fill('Tháng sử dụng dịch vụ (ngày đầu tháng)', '2027-01-01')
    await fill('Nhà cung cấp', 'EVN')
    await fill('Số tiền theo thông báo (VND)', '850000')
    await userEvent.click(screen.getByRole('button', { name: 'Ghi thông báo' }))

    expect(await screen.findByText('Nhập chỉ số đầu.')).toBeInTheDocument()
    expect(screen.getByText('Nhập chỉ số cuối.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('labels a replacement submission and keeps the business key fixed', () => {
    renderForm(vi.fn(), REPLACED)

    expect(screen.getByRole('button', { name: 'Ghi thông báo thay thế' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Nhà cung cấp')).toBeNull()
    expect(screen.getByText(/giữ nguyên khi thay thế/)).toBeInTheDocument()
  })

  it('submits a replacement only with a reason, sending the trimmed reason separately', async () => {
    const onSubmit = renderForm(vi.fn(), REPLACED)
    await userEvent.click(screen.getByRole('button', { name: 'Ghi thông báo thay thế' }))

    expect(await screen.findByText('Nhập lý do.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()

    await userEvent.type(screen.getByLabelText('Lý do điều chỉnh'), '  Nhà cung cấp sửa số tiền ')
    await userEvent.click(screen.getByRole('button', { name: 'Ghi thông báo thay thế' }))

    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({
        apartmentId: 'apartment-1',
        utilityType: 'ELECTRICITY',
        amount: 850000,
        readingFrom: 100,
        readingTo: 220,
      }),
      'Nhà cung cấp sửa số tiền',
    )
  })
})
