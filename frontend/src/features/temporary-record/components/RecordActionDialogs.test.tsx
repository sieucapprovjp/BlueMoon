import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  cancelTemporaryRecord,
  endTemporaryRecord,
  updateTemporaryRecord,
} from '../api/temporaryRecords'
import type { TemporaryAbsence } from '../types/temporaryRecord'
import { CancelRecordDialog } from './CancelRecordDialog'
import { EditRecordDialog } from './EditRecordDialog'
import { EndRecordDialog } from './EndRecordDialog'

vi.mock('../api/temporaryRecords', () => ({
  listTemporaryRecords: vi.fn(),
  registerTemporaryRecord: vi.fn(),
  endTemporaryRecord: vi.fn(),
  cancelTemporaryRecord: vi.fn(),
  updateTemporaryRecord: vi.fn(),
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

describe('EditRecordDialog', () => {
  const open = () =>
    userEvent.click(screen.getByRole('button', { name: 'Sửa khai báo tạm vắng của Nguyen A' }))
  const save = () => userEvent.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))

  it('starts from the stored values and refuses an unchanged save', async () => {
    renderWithClient(<EditRecordDialog kind="absence" record={record} personName="Nguyen A" />)

    await open()
    expect(await screen.findByLabelText('Nơi đến')).toHaveValue('Đà Nẵng')
    expect(screen.getByLabelText('Ngày kết thúc dự kiến')).toHaveValue('2026-11-20')
    await save()

    expect(await screen.findByText('Chưa có thay đổi nào để lưu.')).toBeInTheDocument()
    expect(updateTemporaryRecord).not.toHaveBeenCalled()
  })

  it('checks the date order locally and lets the user fix it and save again', async () => {
    vi.mocked(updateTemporaryRecord).mockResolvedValueOnce({ ...record, reason: 'Đổi lịch' })
    renderWithClient(<EditRecordDialog kind="absence" record={record} personName="Nguyen A" />)

    await open()
    const end = await screen.findByLabelText('Ngày kết thúc dự kiến')
    await userEvent.clear(end)
    await userEvent.type(end, '2026-11-10')
    await save()
    expect(
      await screen.findByText('Ngày kết thúc dự kiến phải sau ngày bắt đầu.'),
    ).toBeInTheDocument()
    expect(updateTemporaryRecord).not.toHaveBeenCalled()

    await userEvent.clear(end)
    await userEvent.type(end, '2026-11-20')
    const reason = screen.getByLabelText('Lý do')
    await userEvent.clear(reason)
    await userEvent.type(reason, 'Đổi lịch')
    await save()

    expect(updateTemporaryRecord).toHaveBeenCalledWith('absence', 'absence-1', {
      reason: 'Đổi lịch',
    })
  })

  it('sends only changed fields and refreshes the lists of that kind', async () => {
    vi.mocked(updateTemporaryRecord).mockResolvedValueOnce({ ...record, destination: 'Huế' })
    const { queryClient } = renderWithClient(
      <EditRecordDialog kind="absence" record={record} personName="Nguyen A" />,
    )
    const invalidate = vi.spyOn(queryClient, 'invalidateQueries')

    await open()
    const place = await screen.findByLabelText('Nơi đến')
    await userEvent.clear(place)
    await userEvent.type(place, 'Huế')
    await save()

    expect(updateTemporaryRecord).toHaveBeenCalledWith('absence', 'absence-1', {
      destination: 'Huế',
    })
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['temporary-record', 'absence'] })
  })

  it('uses previousLocation for residences', async () => {
    vi.mocked(updateTemporaryRecord).mockResolvedValueOnce(record)
    renderWithClient(
      <EditRecordDialog
        kind="residence"
        record={{ ...record, apartmentId: 'apt-1', previousLocation: 'Hà Nội' } as never}
        personName="Nguyen A"
      />,
    )

    await userEvent.click(screen.getByRole('button', { name: 'Sửa khai báo tạm trú của Nguyen A' }))
    const place = await screen.findByLabelText('Nơi ở trước đây')
    await userEvent.clear(place)
    await userEvent.type(place, 'Đà Lạt')
    await save()

    expect(updateTemporaryRecord).toHaveBeenCalledWith('residence', 'absence-1', {
      previousLocation: 'Đà Lạt',
    })
  })

  it('keeps the dialog open and explains an overlap or a state conflict', async () => {
    vi.mocked(updateTemporaryRecord).mockRejectedValueOnce(
      apiFailure(409, 'TEMPORARY_RECORD_OVERLAP'),
    )
    renderWithClient(<EditRecordDialog kind="absence" record={record} personName="Nguyen A" />)

    await open()
    const reason = await screen.findByLabelText('Lý do')
    await userEvent.clear(reason)
    await userEvent.type(reason, 'Đổi lịch')
    await save()

    expect(await screen.findByText(/chồng lấn thời gian/)).toBeInTheDocument()
    expect(screen.getByLabelText('Lý do')).toHaveValue('Đổi lịch')
  })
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
