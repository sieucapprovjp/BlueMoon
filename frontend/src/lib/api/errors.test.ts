import type { AxiosError } from 'axios'
import { describe, expect, it } from 'vitest'
import { isNotFound, toApiError } from './errors'

function axiosLikeError(status: number, data: unknown): AxiosError {
  return { isAxiosError: true, response: { status, data } } as unknown as AxiosError
}

describe('toApiError', () => {
  it('maps the documented error envelope', () => {
    const error = toApiError(
      axiosLikeError(422, {
        error: {
          code: 'VALIDATION_FAILED',
          message: 'Input validation failed.',
          requestId: 'request-1',
          details: [{ field: 'floor', code: 'INVALID_VALUE', message: 'Invalid.' }],
        },
      }),
    )

    expect(error).toMatchObject({
      status: 422,
      code: 'VALIDATION_FAILED',
      message: 'Dữ liệu chưa hợp lệ. Vui lòng kiểm tra lại.',
      requestId: 'request-1',
      fieldErrors: { floor: 'Giá trị không hợp lệ.' },
    })
  })

  it('keeps only the first message per field', () => {
    const error = toApiError(
      axiosLikeError(422, {
        error: {
          code: 'VALIDATION_FAILED',
          details: [
            { field: 'code', code: 'INVALID_VALUE', message: 'First.' },
            { field: 'code', code: 'INVALID_VALUE', message: 'Second.' },
          ],
        },
      }),
    )

    expect(error.fieldErrors).toEqual({ code: 'Giá trị không hợp lệ.' })
  })

  it('exposes conflict status so the form can flag a duplicate code', () => {
    const error = toApiError(
      axiosLikeError(409, { error: { code: 'DATA_CONFLICT', message: 'Duplicate.' } }),
    )

    expect(error.status).toBe(409)
    expect(error.code).toBe('DATA_CONFLICT')
    expect(error.message).toBe('Dữ liệu bị trùng hoặc xung đột với dữ liệu hiện có.')
  })

  it('treats a missing response as a network error', () => {
    const error = toApiError({ isAxiosError: true } as AxiosError)

    expect(error).toMatchObject({ status: null, code: 'NETWORK_ERROR' })
  })

  it('falls back safely for unknown throwables', () => {
    const error = toApiError(new Error('boom'))

    expect(error).toMatchObject({ status: null, code: 'UNKNOWN_ERROR', details: [] })
    expect(error.message).toBe('Đã xảy ra lỗi không mong muốn. Vui lòng thử lại.')
  })

  it('recognizes not found responses', () => {
    expect(isNotFound(toApiError(axiosLikeError(404, {})))).toBe(true)
    expect(isNotFound(null)).toBe(false)
  })
})
