import axios from 'axios'
import { apiClient } from './client'

/** Query values that are blank are left out, so callers can pass filter state as is. */
type DownloadParams = Record<string, string | undefined>

/** A failed blob request carries its JSON error as a Blob; turn it back so `toApiError` can read it. */
async function parseErrorBody(error: unknown): Promise<unknown> {
  if (axios.isAxiosError(error) && error.response?.data instanceof Blob) {
    try {
      error.response.data = JSON.parse(await error.response.data.text()) as unknown
    } catch {
      error.response.data = undefined
    }
  }
  return error
}

export function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

/** Downloads a server-generated file using the authenticated client; rejects with an Axios error. */
export async function downloadFile(
  path: string,
  params: DownloadParams,
  filename: string,
): Promise<void> {
  const query = Object.fromEntries(Object.entries(params).filter(([, value]) => value))
  try {
    const response = await apiClient.get<Blob>(path, { params: query, responseType: 'blob' })
    saveBlob(response.data, filename)
  } catch (error) {
    throw await parseErrorBody(error)
  }
}
