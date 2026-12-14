import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { listApartments } from '@/features/apartment/api/apartments'
import { UtilityNoticeForm } from './UtilityNoticeForm'

vi.mock('@/features/apartment/api/apartments', () => ({
  listApartments: vi.fn(),
  getApartment: vi.fn(),
}))

function renderForm(onSubmit = vi.fn(), replacesNoticeId?: string) {
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter>
        <UtilityNoticeForm
          isSubmitting={false}
          serverError={null}
          onSubmit={onSubmit}
          {...(replacesNoticeId ? { replacesNoticeId } : {})}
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
    await fill('Hạn nộp', '2027-02-05')
    await userEvent.click(screen.getByRole('button', { name: 'Ghi thông báo' }))

    expect(onSubmit).toHaveBeenCalledWith({
      apartmentId: 'apartment-1',
      utilityType: 'INTERNET',
      serviceMonth: '2027-01-01',
      provider: 'FPT',
      amountVnd: 220000,
      dueDate: '2027-02-05',
    })
  })

  it('labels a replacement submission accordingly', () => {
    renderForm(vi.fn(), 'notice-0')
    expect(screen.getByRole('button', { name: 'Ghi thông báo thay thế' })).toBeInTheDocument()
  })
})
