import { Alert, Button, Form, Modal } from '@heroui/react'
import { useState, type FormEvent, type ReactNode } from 'react'
import { toApiError } from '@/lib/api/errors'

interface FormDialogProps {
  triggerLabel: string
  triggerAriaLabel?: string
  title: string
  submitLabel: string
  variant?: 'primary' | 'secondary' | 'danger'
  children: ReactNode
  /** Resets the caller's field state each time the dialog opens. */
  onOpen?: () => void
  /** Return a message to keep the dialog open (client validation); throw for API errors. */
  onSubmit: () => Promise<string | void>
}

/** One modal form shell shared by the household actions: pending state, API error alert, close on success. */
export function FormDialog({
  triggerLabel,
  triggerAriaLabel,
  title,
  submitLabel,
  variant = 'secondary',
  children,
  onOpen,
  onSubmit,
}: FormDialogProps) {
  const [isOpen, setOpen] = useState(false)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<string | null>(null)

  function handleOpenChange(open: boolean) {
    setOpen(open)
    if (open) {
      setError(null)
      onOpen?.()
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending) return
    setPending(true)
    setError(null)
    try {
      const message = await onSubmit()
      if (message) setError(message)
      else setOpen(false)
    } catch (caught) {
      setError(toApiError(caught).message)
    } finally {
      setPending(false)
    }
  }

  return (
    <Modal isOpen={isOpen} onOpenChange={handleOpenChange}>
      <Button
        size="sm"
        variant={variant === 'danger' ? 'danger' : variant}
        aria-label={triggerAriaLabel ?? triggerLabel}
      >
        {triggerLabel}
      </Button>
      <Modal.Backdrop>
        <Modal.Container>
          <Modal.Dialog aria-label={title}>
            <Modal.CloseTrigger />
            <Form validationBehavior="aria" onSubmit={(event) => void handleSubmit(event)}>
              <Modal.Header>
                <Modal.Heading>{title}</Modal.Heading>
              </Modal.Header>
              <Modal.Body className="flex flex-col gap-4">
                {children}
                {error ? (
                  <Alert status="danger">
                    <Alert.Content>
                      <Alert.Description>{error}</Alert.Description>
                    </Alert.Content>
                  </Alert>
                ) : null}
              </Modal.Body>
              <Modal.Footer>
                <Button slot="close" variant="secondary" isDisabled={pending}>
                  Hủy
                </Button>
                <Button
                  type="submit"
                  variant={variant === 'danger' ? 'danger' : 'primary'}
                  isDisabled={pending}
                >
                  {pending ? 'Đang lưu…' : submitLabel}
                </Button>
              </Modal.Footer>
            </Form>
          </Modal.Dialog>
        </Modal.Container>
      </Modal.Backdrop>
    </Modal>
  )
}
