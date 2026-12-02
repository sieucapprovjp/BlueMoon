import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import type { ApiError } from '@/lib/api/errors'
import type { PersonGender } from '../types/person'
import { PersonForm } from './PersonForm'

function renderForm(
  options: {
    initialValues?: {
      fullName: string
      gender?: PersonGender | null
      phone?: string | null
      email?: string | null
      nationalId?: string | null
    }
    submitLabel?: string
    serverError?: ApiError | null
    onSubmit?: (request: unknown) => void
  } = {},
) {
  const onSubmit = options.onSubmit ?? vi.fn()

  render(
    <MemoryRouter>
      <PersonForm
        initialValues={options.initialValues ?? { fullName: '' }}
        submitLabel={options.submitLabel ?? 'Thêm cư dân'}
        isSubmitting={false}
        serverError={options.serverError ?? null}
        onSubmit={onSubmit}
      />
    </MemoryRouter>,
  )

  return { onSubmit }
}

describe('PersonForm', () => {
  it('shows an error when fullName is empty', async () => {
    const { onSubmit } = renderForm()

    await userEvent.click(screen.getByRole('button', { name: 'Thêm cư dân' }))

    expect(await screen.findByText('Vui lòng nhập họ tên.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('submits trimmed contract values', async () => {
    const { onSubmit } = renderForm()

    await userEvent.type(screen.getByLabelText('Họ tên'), 'Nguyen Van A')
    await userEvent.click(screen.getByRole('button', { name: 'Thêm cư dân' }))

    expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({ fullName: 'Nguyen Van A' }))
  })

  it('pre-fills existing values when editing', () => {
    renderForm({
      initialValues: {
        fullName: 'Nguyen Van A',
        nationalId: '001092001234',
        phone: '0912345678',
        email: 'a@example.com',
      },
      submitLabel: 'Lưu thay đổi',
    })

    expect(screen.getByLabelText('Họ tên')).toHaveValue('Nguyen Van A')
    expect(screen.getByLabelText('Số CCCD')).toHaveValue('001092001234')
    expect(screen.getByRole('button', { name: 'Lưu thay đổi' })).toBeInTheDocument()
  })

  it('flags a duplicate national ID conflict on the nationalId field', () => {
    renderForm({
      serverError: {
        status: 409,
        code: 'DATA_CONFLICT',
        message: 'Dữ liệu bị trùng hoặc xung đột với dữ liệu hiện có.',
        details: [],
        fieldErrors: {},
      },
    })

    expect(screen.getByText('Số CCCD đã tồn tại.')).toBeInTheDocument()
  })

  it('maps server validation details onto the matching field', () => {
    renderForm({
      serverError: {
        status: 422,
        code: 'VALIDATION_FAILED',
        message: 'Dữ liệu chưa hợp lệ. Vui lòng kiểm tra lại.',
        details: [],
        fieldErrors: { nationalId: 'Giá trị không hợp lệ.' },
      },
    })

    expect(screen.getByText('Giá trị không hợp lệ.')).toBeInTheDocument()
    expect(
      screen.queryByText('Dữ liệu chưa hợp lệ. Vui lòng kiểm tra lại.'),
    ).not.toBeInTheDocument()
  })

  it('shows a form-level alert for server errors without a field mapping', () => {
    renderForm({
      serverError: {
        status: 500,
        code: 'INTERNAL_ERROR',
        message: 'Máy chủ gặp lỗi. Vui lòng thử lại sau.',
        details: [],
        fieldErrors: {},
      },
    })

    expect(screen.getByText('Máy chủ gặp lỗi. Vui lòng thử lại sau.')).toBeInTheDocument()
  })

  it('rejects an invalid CCCD format client-side', async () => {
    const { onSubmit } = renderForm()

    await userEvent.type(screen.getByLabelText('Họ tên'), 'Nguyen Van A')
    await userEvent.type(screen.getByLabelText('Số CCCD'), '123')
    await userEvent.click(screen.getByRole('button', { name: 'Thêm cư dân' }))

    expect(await screen.findByText('Số CCCD phải gồm đúng 12 chữ số.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })
})
