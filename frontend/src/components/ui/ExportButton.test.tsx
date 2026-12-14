import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { downloadFile } from '@/lib/api/download'
import { ExportButton } from './ExportButton'

vi.mock('@/lib/api/download', () => ({ downloadFile: vi.fn() }))

beforeEach(() => vi.clearAllMocks())

describe('ExportButton', () => {
  it('downloads with the given path, filters and file name, then becomes available again', async () => {
    vi.mocked(downloadFile).mockResolvedValue()
    render(
      <ExportButton
        label="Xuất CSV"
        path="/api/v1/temporary-absences/export"
        params={{ status: 'ENDED' }}
        filename="tam-vang.csv"
      />,
    )

    await userEvent.click(screen.getByRole('button', { name: 'Xuất CSV' }))

    await waitFor(() =>
      expect(downloadFile).toHaveBeenCalledWith(
        '/api/v1/temporary-absences/export',
        { status: 'ENDED' },
        'tam-vang.csv',
      ),
    )
    expect(await screen.findByRole('button', { name: 'Xuất CSV' })).toBeEnabled()
  })

  it('recovers from a failed download so the user can retry', async () => {
    vi.mocked(downloadFile).mockRejectedValue(new Error('network'))
    render(<ExportButton label="Xuất CSV" path="/x" filename="x.csv" />)

    await userEvent.click(screen.getByRole('button', { name: 'Xuất CSV' }))

    expect(await screen.findByRole('button', { name: 'Xuất CSV' })).toBeEnabled()
    expect(downloadFile).toHaveBeenCalledTimes(1)
  })
})
