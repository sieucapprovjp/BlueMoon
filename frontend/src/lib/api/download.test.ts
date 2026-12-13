import { AxiosError, type AxiosResponse } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { toApiError } from './errors'
import { apiClient } from './client'
import { downloadFile } from './download'

vi.mock('./client', () => ({ apiClient: { get: vi.fn() } }))

beforeEach(() => {
  vi.clearAllMocks()
  URL.createObjectURL = vi.fn(() => 'blob:csv')
  URL.revokeObjectURL = vi.fn()
})

describe('downloadFile', () => {
  it('requests a blob without blank params and saves it under the given name', async () => {
    const clicks: string[] = []
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      clicks.push(this.download)
    })
    vi.mocked(apiClient.get).mockResolvedValue({ data: new Blob(['a,b']) })

    await downloadFile('/api/v1/households/export', { asOf: '', status: 'ENDED' }, 'residents.csv')

    expect(apiClient.get).toHaveBeenCalledWith('/api/v1/households/export', {
      params: { status: 'ENDED' },
      responseType: 'blob',
    })
    expect(clicks).toEqual(['residents.csv'])
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:csv')
  })

  it('turns a blob error body back into a readable API error', async () => {
    const body = { error: { code: 'EXPORT_TOO_LARGE', message: 'too big', details: [] } }
    const failure = new AxiosError('failed', '422', undefined, undefined, {
      status: 422,
      data: new Blob([JSON.stringify(body)]),
    } as AxiosResponse)
    vi.mocked(apiClient.get).mockRejectedValue(failure)

    const error = await downloadFile('/x', {}, 'x.csv').catch((e: unknown) => e)

    expect(toApiError(error).code).toBe('EXPORT_TOO_LARGE')
    expect(toApiError(error).status).toBe(422)
  })
})
