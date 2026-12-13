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
import { KIND_COPY } from '../format'
import { useUpdateTemporaryRecord } from '../queries/temporaryRecordQueries'
import type { TemporaryRecord, TemporaryRecordKind } from '../types/temporaryRecord'
import {
  editValuesOf,
  toUpdateBody,
  validateTemporaryRecordEdit,
  type TemporaryRecordEditErrors,
  type TemporaryRecordEditValues,
} from '../validation'

interface EditRecordDialogProps {
  kind: TemporaryRecordKind
  record: TemporaryRecord
  personName: string
}

/**
 * Edits dates, place and reason of a registered record. The person, household and apartment
 * are fixed (cancel and register again to change them); the backend revalidates coverage and overlaps.
 */
export function EditRecordDialog({ kind, record, personName }: EditRecordDialogProps) {
  const copy = KIND_COPY[kind]
  const mutation = useUpdateTemporaryRecord(kind)
  const original = editValuesOf(record)
  const [isOpen, setOpen] = useState(false)
  const [values, setValues] = useState<TemporaryRecordEditValues>(original)
  const [clientErrors, setClientErrors] = useState<TemporaryRecordEditErrors>({})
  const [serverError, setServerError] = useState<ApiError | null>(null)

  function handleOpenChange(open: boolean) {
    setOpen(open)
    if (open) {
      setValues(editValuesOf(record))
      setClientErrors({})
      setServerError(null)
    }
  }

  function patch(changes: Partial<TemporaryRecordEditValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors({})
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (mutation.isPending) return
    const errors = validateTemporaryRecordEdit(kind, values, original)
    setClientErrors(errors)
    setServerError(null)
    if (Object.keys(errors).length > 0) return

    mutation.mutate(
      { id: record.id, body: toUpdateBody(kind, values, original) },
      {
        onSuccess: () => {
          Toast.toast.success(`Đã cập nhật ${copy.noun} của ${personName}.`)
          setOpen(false)
        },
        onError: (error) => setServerError(toApiError(error)),
      },
    )
  }

  const placeField = kind === 'absence' ? 'destination' : 'previousLocation'
  const serverFields = serverError?.fieldErrors ?? {}
  const errors = {
    startDate: clientErrors.startDate ?? serverFields.startDate,
    expectedEndDate: clientErrors.expectedEndDate ?? serverFields.expectedEndDate,
    place: clientErrors.place ?? serverFields[placeField],
    reason: clientErrors.reason ?? serverFields.reason,
  }
  const hasFieldErrors = Object.values(errors).some(Boolean)
  const generalError =
    clientErrors.form ?? (serverError && !hasFieldErrors ? serverError.message : null)

  return (
    <Modal isOpen={isOpen} onOpenChange={handleOpenChange}>
      <Button size="sm" variant="secondary" aria-label={`Sửa ${copy.noun} của ${personName}`}>
        Sửa
      </Button>
      <Modal.Backdrop>
        <Modal.Container>
          <Modal.Dialog aria-label={`Sửa ${copy.noun}`}>
            <Modal.CloseTrigger />
            <Form validationBehavior="aria" onSubmit={handleSubmit}>
              <Modal.Header>
                <Modal.Heading>{`Sửa ${copy.noun} của ${personName}`}</Modal.Heading>
              </Modal.Header>
              <Modal.Body className="flex flex-col gap-4">
                <TextField
                  value={values.startDate}
                  onChange={(value) => patch({ startDate: value })}
                  type="date"
                  isInvalid={Boolean(errors.startDate)}
                >
                  <Label>Ngày bắt đầu</Label>
                  <Input />
                  <FieldError>{errors.startDate}</FieldError>
                </TextField>
                <TextField
                  value={values.expectedEndDate}
                  onChange={(value) => patch({ expectedEndDate: value })}
                  type="date"
                  isInvalid={Boolean(errors.expectedEndDate)}
                >
                  <Label>Ngày kết thúc dự kiến</Label>
                  <Input />
                  <FieldError>{errors.expectedEndDate}</FieldError>
                </TextField>
                <TextField
                  value={values.place}
                  onChange={(value) => patch({ place: value })}
                  isInvalid={Boolean(errors.place)}
                >
                  <Label>{copy.placeLabel}</Label>
                  <Input />
                  <FieldError>{errors.place}</FieldError>
                </TextField>
                <TextField
                  value={values.reason}
                  onChange={(value) => patch({ reason: value })}
                  isInvalid={Boolean(errors.reason)}
                >
                  <Label>Lý do</Label>
                  <Input />
                  <FieldError>{errors.reason}</FieldError>
                </TextField>
                {generalError ? (
                  <Alert status="danger">
                    <Alert.Content>
                      <Alert.Description>{generalError}</Alert.Description>
                    </Alert.Content>
                  </Alert>
                ) : null}
              </Modal.Body>
              <Modal.Footer>
                <Button slot="close" variant="secondary" isDisabled={mutation.isPending}>
                  Hủy
                </Button>
                <Button type="submit" variant="primary" isDisabled={mutation.isPending}>
                  {mutation.isPending ? 'Đang lưu…' : 'Lưu thay đổi'}
                </Button>
              </Modal.Footer>
            </Form>
          </Modal.Dialog>
        </Modal.Container>
      </Modal.Backdrop>
    </Modal>
  )
}
