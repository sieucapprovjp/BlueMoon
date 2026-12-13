import {
  AlertDialog,
  Button,
  FieldError,
  Label,
  TextField,
  TextArea,
  Toast,
  buttonVariants,
} from '@heroui/react'
import { useState } from 'react'
import { toApiError } from '@/lib/api/errors'

interface ReverseReceiptDialogProps {
  receiptNumber: string
  /** Runs the reversal for this receipt; rejects with an Axios error on failure. */
  onReverse: (reason: string) => Promise<unknown>
}

/** One-time, reasoned reversal: the receipt stays on record and its balances reopen. */
export function ReverseReceiptDialog({ receiptNumber, onReverse }: ReverseReceiptDialogProps) {
  const [reason, setReason] = useState('')
  const [pending, setPending] = useState(false)
  const blank = reason.trim().length === 0

  async function confirm() {
    setPending(true)
    try {
      await onReverse(reason.trim())
      Toast.toast.success(`Đã hoàn tác phiếu ${receiptNumber}.`)
      setReason('')
    } catch (failure) {
      Toast.toast.danger(toApiError(failure).message)
    } finally {
      setPending(false)
    }
  }

  return (
    <AlertDialog>
      <AlertDialog.Trigger
        aria-label={`Hoàn tác phiếu ${receiptNumber}`}
        className={buttonVariants({ variant: 'danger-soft', size: 'sm' })}
      >
        Hoàn tác
      </AlertDialog.Trigger>
      <AlertDialog.Backdrop>
        <AlertDialog.Container>
          <AlertDialog.Dialog>
            <AlertDialog.Header>
              <AlertDialog.Icon status="danger" />
              <AlertDialog.Heading>Hoàn tác phiếu {receiptNumber}?</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>
              <div className="flex flex-col gap-3">
                <p>
                  Phiếu được giữ nguyên trong lịch sử nhưng không còn tính vào số đã thu; các khoản
                  phí liên quan được mở lại. Mỗi phiếu chỉ hoàn tác được một lần.
                </p>
                <TextField value={reason} onChange={setReason} isInvalid={blank && reason !== ''}>
                  <Label>Lý do hoàn tác</Label>
                  <TextArea />
                  <FieldError>
                    {blank && reason !== '' ? 'Nhập lý do hoàn tác.' : undefined}
                  </FieldError>
                </TextField>
              </div>
            </AlertDialog.Body>
            <AlertDialog.Footer>
              <Button slot="close" variant="secondary">
                Hủy
              </Button>
              <Button
                slot="close"
                variant="danger"
                isDisabled={blank || pending}
                onPress={() => void confirm()}
              >
                Hoàn tác phiếu
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </AlertDialog>
  )
}
