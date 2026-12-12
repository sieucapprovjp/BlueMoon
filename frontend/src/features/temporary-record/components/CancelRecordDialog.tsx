import { AlertDialog, Button, Toast, buttonVariants } from '@heroui/react'
import { toApiError } from '@/lib/api/errors'
import { KIND_COPY } from '../format'
import { useCancelTemporaryRecord } from '../queries/temporaryRecordQueries'
import type { TemporaryRecord, TemporaryRecordKind } from '../types/temporaryRecord'

interface CancelRecordDialogProps {
  kind: TemporaryRecordKind
  record: TemporaryRecord
  personName: string
}

/** Confirms cancelling a registered record (kept as history, not deleted). */
export function CancelRecordDialog({ kind, record, personName }: CancelRecordDialogProps) {
  const copy = KIND_COPY[kind]
  const mutation = useCancelTemporaryRecord(kind)

  function handleConfirm() {
    if (mutation.isPending) return
    mutation.mutate(record.id, {
      onSuccess: () => Toast.toast.success(`Đã hủy ${copy.noun} của ${personName}.`),
      onError: (error) => Toast.toast.danger(toApiError(error).message),
    })
  }

  return (
    <AlertDialog>
      <AlertDialog.Trigger
        aria-label={`Hủy ${copy.noun} của ${personName}`}
        className={buttonVariants({ variant: 'danger-soft', size: 'sm' })}
      >
        Hủy khai báo
      </AlertDialog.Trigger>
      <AlertDialog.Backdrop>
        <AlertDialog.Container>
          <AlertDialog.Dialog>
            <AlertDialog.Header>
              <AlertDialog.Icon status="danger" />
              <AlertDialog.Heading>{`Hủy ${copy.noun} của ${personName}?`}</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>
              Khai báo sẽ chuyển sang trạng thái đã hủy và vẫn được lưu trong lịch sử. Không thể
              hoàn tác thao tác này.
            </AlertDialog.Body>
            <AlertDialog.Footer>
              <Button slot="close" variant="secondary" isDisabled={mutation.isPending}>
                Giữ lại
              </Button>
              <Button
                slot="close"
                variant="danger"
                isDisabled={mutation.isPending}
                onPress={handleConfirm}
              >
                Hủy khai báo
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </AlertDialog>
  )
}
