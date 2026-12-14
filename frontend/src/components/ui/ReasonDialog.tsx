import {
  AlertDialog,
  Button,
  FieldError,
  Label,
  TextArea,
  TextField,
  Toast,
  buttonVariants,
} from '@heroui/react'
import { useState } from 'react'
import { toApiError } from '@/lib/api/errors'

interface ReasonDialogProps {
  triggerLabel: string
  triggerAriaLabel: string
  heading: string
  description: string
  confirmLabel: string
  successMessage: string
  /** Runs the action with the trimmed reason; rejects with an Axios error on failure. */
  onConfirm: (reason: string) => Promise<unknown>
}

/** A reasoned, confirmed action such as voiding a charge; blank reasons are never sent. */
export function ReasonDialog({
  triggerLabel,
  triggerAriaLabel,
  heading,
  description,
  confirmLabel,
  successMessage,
  onConfirm,
}: ReasonDialogProps) {
  const [reason, setReason] = useState('')
  const [pending, setPending] = useState(false)
  const blank = reason.trim().length === 0

  async function confirm() {
    setPending(true)
    try {
      await onConfirm(reason.trim())
      Toast.toast.success(successMessage)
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
        aria-label={triggerAriaLabel}
        className={buttonVariants({ variant: 'danger-soft', size: 'sm' })}
      >
        {triggerLabel}
      </AlertDialog.Trigger>
      <AlertDialog.Backdrop>
        <AlertDialog.Container>
          <AlertDialog.Dialog>
            <AlertDialog.Header>
              <AlertDialog.Icon status="danger" />
              <AlertDialog.Heading>{heading}</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>
              <div className="flex flex-col gap-3">
                <p>{description}</p>
                <TextField value={reason} onChange={setReason} isInvalid={blank && reason !== ''}>
                  <Label>Lý do</Label>
                  <TextArea />
                  <FieldError>{blank && reason !== '' ? 'Nhập lý do.' : undefined}</FieldError>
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
                {confirmLabel}
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </AlertDialog>
  )
}
