import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { cancelTemporaryRecord, endTemporaryRecord } from '../api/temporaryRecords'
import type { TemporaryAbsence } from '../types/temporaryRecord'
import { CancelRecordDialog } from './CancelRecordDialog'
import { EndRecordDialog } from './EndRecordDialog'

vi.mock('../api/temporaryRecords', () => ({
  listTemporaryRecords: vi.fn(),
  registerTemporaryRecord: vi.fn(),
  endTemporaryRecord: vi.fn(),
  cancelTemporaryRecord: vi.fn(),
}))

const record: TemporaryAbsence = {
  id: 'absence-1',
  personId: 'person-1',
  householdId: '019ac400-0000-7000-8000-000000000002',
  startDate: '2026-11-10',
  expectedEndDate: '2026-11-20',
  destination: 'Đà Nẵng',
  reason: 'Thăm gia đình',
  status: 'REGISTERED',
  createdAt: '2026-11-09T07:00:00Z',
  updatedAt: '2026-11-09T07:00:00Z',
}

function renderWithClient(ui: React.ReactElement) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  render(<QueryClientProvider client={queryClient}>{ui}</QueryClientProvider>)
  return { queryClient }
}

function apiFailure(status: number, code: string) {
  const error = new AxiosError('failed')
  error.response = {
    status,
    data: { error: { code, message: 'x', details: [] } },
  } as AxiosError['response']
  return error
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('EndRecordDialog', () => {
  const open = () =>
    userEvent.click(screen.getByRole('button', { name: 'Kết thúc khai báo tạm vắng của Nguyen A' }))

  it('validates the actual end date before calling the API', async () => {
    renderWithClient(<EndRecordDialog kind="absence" record={record} personName="Nguyen A" />)

    await open()
    await userEvent.type(await screen.findByLabelText('Ngày kết thúc thực tế'), '2026-11-10')
    await userEvent.click(screen.getByRole('button', { name: 'Xác nhận kết thúc' }))

    expect(
      await screen.findByText('Ngày kết thúc thực tế phải sau ngày bắt đầu.'),
    ).toBeInTheDocument()
    expect(endTemporaryRecord).not.toHaveBeenCalled()
  })

  it('ends the record and refreshes the absence lists', async () => {
    vi.mocked(endTemporaryRecord).mockResolvedValueOnce({
      ...record,
      status: 'ENDED',
      actualEndDate: '2026-11-15',
    })
    const { queryClient } = renderWithClient(
      <EndRecordDialog kind="absence" record={record} personName="Nguyen A" />,
    )
    const invalidate = vi.spyOn(queryClient, 'invalidateQueries')

    await open()
    await userEvent.type(await screen.findByLabelText('Ngày kết thúc thực tế'), '2026-11-15')
    await userEvent.click(screen.getByRole('button', { name: 'Xác nhận kết thúc' }))

    expect(endTemporaryRecord).toHaveBeenCalledWith('absence', 'absence-1', {
      actualEndDate: '2026-11-15',
    })
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['temporary-record', 'absence'] })
  })

  it('keeps the dialog open and explains a state conflict', async () => {
    vi.mocked(endTemporaryRecord).mockRejectedValueOnce(
      apiFailure(409, 'TEMPORARY_RECORD_STATE_CONFLICT'),
    )
    renderWithClient(<EndRecordDialog kind="absence" record={record} personName="Nguyen A" />)

    await open()
    await userEvent.type(await screen.findByLabelText('Ngày kết thúc thực tế'), '2026-11-15')
    await userEvent.click(screen.getByRole('button', { name: 'Xác nhận kết thúc' }))

    expect(
      await screen.findByText('Khai báo không còn ở trạng thái đang hiệu lực.'),
    ).toBeInTheDocument()
    expect(screen.getByLabelText('Ngày kết thúc thực tế')).toBeInTheDocument()
  })
})

describe('CancelRecordDialog', () => {
  const open = () =>
    userEvent.click(screen.getByRole('button', { name: 'Hủy khai báo tạm trú của Nguyen A' }))

  it('asks for confirmation before cancelling', async () => {
    renderWithClient(<CancelRecordDialog kind="residence" record={record} personName="Nguyen A" />)

    await open()

    expect(
      await screen.findByRole('heading', { name: 'Hủy khai báo tạm trú của Nguyen A?' }),
    ).toBeInTheDocument()
    expect(cancelTemporaryRecord).not.toHaveBeenCalled()
  })

  it('cancels the record and refreshes the residence lists after confirmation', async () => {
    vi.mocked(cancelTemporaryRecord).mockResolvedValueOnce({
      ...record,
      status: 'CANCELLED',
      cancelledAt: '2026-11-09T08:00:00Z',
    })
    const { queryClient } = renderWithClient(
      <CancelRecordDialog kind="residence" record={record} personName="Nguyen A" />,
    )
    const invalidate = vi.spyOn(queryClient, 'invalidateQueries')

    await open()
    const buttons = await screen.findAllByRole('button', { name: 'Hủy khai báo' })
    await userEvent.click(buttons[buttons.length - 1] as HTMLElement)

    expect(cancelTemporaryRecord).toHaveBeenCalledWith('residence', 'absence-1')
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['temporary-record', 'residence'] })
  })

  it('can be dismissed without calling the API', async () => {
    renderWithClient(<CancelRecordDialog kind="residence" record={record} personName="Nguyen A" />)

    await open()
    await userEvent.click(await screen.findByRole('button', { name: 'Giữ lại' }))

    expect(cancelTemporaryRecord).not.toHaveBeenCalled()
  })
})
