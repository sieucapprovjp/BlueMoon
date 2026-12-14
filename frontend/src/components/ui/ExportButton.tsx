import { Button, Toast } from '@heroui/react'
import { useState } from 'react'
import { downloadFile } from '@/lib/api/download'
import { toApiError } from '@/lib/api/errors'

interface ExportButtonProps {
  label: string
  path: string
  params?: Record<string, string | undefined>
  filename: string
}

// Shown instead of the English server text, which the shared error map has no entry for.
const TOO_LARGE = 'Có quá nhiều dòng để xuất (tối đa 20.000). Hãy thu hẹp bộ lọc rồi thử lại.'

/** Downloads a CSV handoff file (FR-RES-007) with the signed-in session. */
export function ExportButton({ label, path, params = {}, filename }: ExportButtonProps) {
  const [pending, setPending] = useState(false)

  async function run() {
    setPending(true)
    try {
      await downloadFile(path, params, filename)
    } catch (failure) {
      const error = toApiError(failure)
      Toast.toast.danger(error.code === 'EXPORT_TOO_LARGE' ? TOO_LARGE : error.message)
    } finally {
      setPending(false)
    }
  }

  return (
    <Button variant="secondary" isDisabled={pending} onPress={() => void run()}>
      {pending ? 'Đang xuất…' : label}
    </Button>
  )
}
