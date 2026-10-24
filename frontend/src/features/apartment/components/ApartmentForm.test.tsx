import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import type { ApiError } from '@/lib/api/errors'
import { ApartmentForm } from './ApartmentForm'

function renderForm(
  options: {
    initialValues?: { code: string; floor?: number; areaSquareMeters?: number }
    submitLabel?: string
    serverError?: ApiError | null
    onSubmit?: (request: unknown) => void
  } = {},
) {
  const onSubmit = options.onSubmit ?? vi.fn()

  render(
    <MemoryRouter>
      <ApartmentForm
        initialValues={options.initialValues ?? { code: '' }}
        submitLabel={options.submitLabel ?? 'Thêm căn hộ'}
        isSubmitting={false}
        serverError={options.serverError ?? null}
        onSubmit={onSubmit}
      />
    </MemoryRouter>,
  )

  return { onSubmit }
}

describe('ApartmentForm', () => {
  it('shows a message for every missing contract field', async () => {
    const { onSubmit } = renderForm()

    await userEvent.click(screen.getByRole('button', { name: 'Thêm căn hộ' }))

    expect(await screen.findByText('Vui lòng nhập mã căn hộ.')).toBeInTheDocument()
    expect(screen.getByText('Vui lòng nhập tầng.')).toBeInTheDocument()
    expect(screen.getByText('Vui lòng nhập diện tích.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('submits trimmed contract values', async () => {
    const { onSubmit } = renderForm()

    await userEvent.type(screen.getByLabelText('Mã căn hộ'), '  a101 ')
    await userEvent.type(screen.getByRole('textbox', { name: 'Tầng' }), '1')
    await userEvent.type(screen.getByRole('textbox', { name: 'Diện tích (m²)' }), '75.5')
    await userEvent.click(screen.getByRole('button', { name: 'Thêm căn hộ' }))

    expect(onSubmit).toHaveBeenCalledWith({ code: 'a101', floor: 1, areaSquareMeters: 75.5 })
  })

  it('pre-fills existing values when editing', () => {
    renderForm({
      initialValues: { code: 'B202', floor: 2, areaSquareMeters: 80 },
      submitLabel: 'Lưu thay đổi',
    })

    expect(screen.getByLabelText('Mã căn hộ')).toHaveValue('B202')
    expect(screen.getByRole('textbox', { name: 'Tầng' })).toHaveValue('2')
    expect(screen.getByRole('textbox', { name: 'Diện tích (m²)' })).toHaveValue('80')
    expect(screen.getByRole('button', { name: 'Lưu thay đổi' })).toBeInTheDocument()
  })

  it('flags a duplicate code conflict on the code field', () => {
    renderForm({
      serverError: {
        status: 409,
        code: 'DATA_CONFLICT',
        message: 'Dữ liệu bị trùng hoặc xung đột với dữ liệu hiện có.',
        details: [],
        fieldErrors: {},
      },
    })

    expect(screen.getByText('Mã căn hộ đã tồn tại.')).toBeInTheDocument()
  })

  it('maps server validation details onto the matching field', () => {
    renderForm({
      serverError: {
        status: 422,
        code: 'VALIDATION_FAILED',
        message: 'Dữ liệu chưa hợp lệ. Vui lòng kiểm tra lại.',
        details: [],
        fieldErrors: { areaSquareMeters: 'Giá trị không hợp lệ.' },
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
})
