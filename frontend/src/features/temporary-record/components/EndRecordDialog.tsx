import {
  Alert,
  Button,
  FieldError,
  Form,
  Input,
  Label,
  Modal,
  TextField,
  Toast,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { toApiError, type ApiError } from '@/lib/api/errors'
import { formatDate } from '@/lib/format/date'
import { KIND_COPY } from '../format'
import { useEndTemporaryRecord } from '../queries/temporaryRecordQueries'
import type { TemporaryRecord, TemporaryRecordKind } from '../types/temporaryRecord'
import { validateEndDate } from '../validation'

interface EndRecordDialogProps {
  kind: TemporaryRecordKind
  record: TemporaryRecord
  personName: string
}

/** Records the actual end date; the backend rechecks coverage and the lifecycle state. */
export function EndRecordDialog({ kind, record, personName }: EndRecordDialogProps) {
  const copy = KIND_COPY[kind]
  const mutation = useEndTemporaryRecord(kind)
  const [isOpen, setOpen] = useState(false)
  const [actualEndDate, setActualEndDate] = useState('')
  const [clientError, setClientError] = useState<string>()
  const [serverError, setServerError] = useState<ApiError | null>(null)

  function handleOpenChange(open: boolean) {
    setOpen(open)
    if (open) {
      setActualEndDate('')
      setClientError(undefined)
      setServerError(null)
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (mutation.isPending) return
    const error = validateEndDate(actualEndDate, record.startDate)
    setClientError(error)
    if (error) return

    mutation.mutate(
      { id: record.id, body: { actualEndDate } },
      {
        onSuccess: () => {
          Toast.toast.success(`Đã kết thúc ${copy.noun} của ${personName}.`)
          setOpen(false)
        },
        onError: (apiError) => setServerError(toApiError(apiError)),
      },
    )
  }

  const fieldError = clientError ?? serverError?.fieldErrors.actualEndDate
  const generalError = serverError && !serverError.fieldErrors.actualEndDate ? serverError : null

  return (
    <Modal isOpen={isOpen} onOpenChange={handleOpenChange}>
      <Button size="sm" variant="secondary" aria-label={`Kết thúc ${copy.noun} của ${personName}`}>
        Kết thúc
      </Button>
      <Modal.Backdrop>
        <Modal.Container>
          <Modal.Dialog aria-label={`Kết thúc ${copy.noun}`}>
            <Modal.CloseTrigger />
            <Form onSubmit={handleSubmit}>
              <Modal.Header>
                <Modal.Heading>{`Kết thúc ${copy.noun} của ${personName}`}</Modal.Heading>
              </Modal.Header>
              <Modal.Body className="flex flex-col gap-4">
                <p className="text-default-500 text-sm">
                  Bắt đầu {formatDate(record.startDate)}, dự kiến kết thúc{' '}
                  {formatDate(record.expectedEndDate)}. Ngày kết thúc thực tế phải sau ngày bắt đầu.
                </p>
                <TextField
                  value={actualEndDate}
                  onChange={(value) => {
                    setActualEndDate(value)
                    setClientError(undefined)
                  }}
                  type="date"
                  isInvalid={Boolean(fieldError)}
                >
                  <Label>Ngày kết thúc thực tế</Label>
                  <Input />
                  <FieldError>{fieldError}</FieldError>
                </TextField>
                {generalError ? (
                  <Alert status="danger">
                    <Alert.Content>
                      <Alert.Description>{generalError.message}</Alert.Description>
                    </Alert.Content>
                  </Alert>
                ) : null}
              </Modal.Body>
              <Modal.Footer>
                <Button slot="close" variant="secondary" isDisabled={mutation.isPending}>
                  Hủy
                </Button>
                <Button type="submit" variant="primary" isDisabled={mutation.isPending}>
                  {mutation.isPending ? 'Đang lưu…' : 'Xác nhận kết thúc'}
                </Button>
              </Modal.Footer>
            </Form>
          </Modal.Dialog>
        </Modal.Container>
      </Modal.Backdrop>
    </Modal>
  )
}
