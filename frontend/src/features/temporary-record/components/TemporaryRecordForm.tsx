import {
  Alert,
  Button,
  Description,
  FieldError,
  Form,
  Input,
  Label,
  TextArea,
  TextField,
  buttonVariants,
} from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import type { ApiError } from '@/lib/api/errors'
import { KIND_COPY } from '../format'
import type {
  TemporaryAbsenceRequest,
  TemporaryRecordKind,
  TemporaryResidenceRequest,
} from '../types/temporaryRecord'
import {
  EMPTY_FORM_VALUES,
  toAbsenceRequest,
  toResidenceRequest,
  validateTemporaryRecord,
  type TemporaryRecordFormErrors,
  type TemporaryRecordFormValues,
} from '../validation'
import { ApartmentPicker } from './ApartmentPicker'
import { PersonPicker } from './PersonPicker'

interface TemporaryRecordFormProps {
  kind: TemporaryRecordKind
  isSubmitting: boolean
  serverError: ApiError | null
  onSubmit: (request: TemporaryAbsenceRequest | TemporaryResidenceRequest) => void
}

export function TemporaryRecordForm({
  kind,
  isSubmitting,
  serverError,
  onSubmit,
}: TemporaryRecordFormProps) {
  const copy = KIND_COPY[kind]
  const [values, setValues] = useState<TemporaryRecordFormValues>(EMPTY_FORM_VALUES)
  const [clientErrors, setClientErrors] = useState<TemporaryRecordFormErrors>({})

  // Server field names follow the request schema; `place` is the destination or
  // previous location depending on the kind.
  const placeField = kind === 'absence' ? 'destination' : 'previousLocation'
  const serverFieldErrors = serverError?.fieldErrors ?? {}
  const errors: TemporaryRecordFormErrors = {
    personId: clientErrors.personId ?? serverFieldErrors.personId,
    householdId: clientErrors.householdId ?? serverFieldErrors.householdId,
    apartmentId: clientErrors.apartmentId ?? serverFieldErrors.apartmentId,
    startDate: clientErrors.startDate ?? serverFieldErrors.startDate,
    expectedEndDate: clientErrors.expectedEndDate ?? serverFieldErrors.expectedEndDate,
    place: clientErrors.place ?? serverFieldErrors[placeField],
    reason: clientErrors.reason ?? serverFieldErrors.reason,
  }

  const hasFieldErrors = Object.values(errors).some(Boolean)
  const generalError = serverError && !hasFieldErrors ? serverError.message : null

  function patch(changes: Partial<TemporaryRecordFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setClientErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes) as (keyof TemporaryRecordFormValues)[]) {
        delete next[field]
      }
      return next
    })
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nextErrors = validateTemporaryRecord(kind, values)
    setClientErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return
    onSubmit(kind === 'absence' ? toAbsenceRequest(values) : toResidenceRequest(values))
  }

  return (
    <Form className="flex max-w-xl flex-col gap-5" onSubmit={handleSubmit}>
      <PersonPicker
        value={values.personId}
        onChange={(personId) => patch({ personId })}
        activeOnly
        error={errors.personId}
      />

      <TextField
        value={values.householdId}
        onChange={(householdId) => patch({ householdId })}
        isInvalid={Boolean(errors.householdId)}
      >
        <Label>Mã hộ</Label>
        <Input placeholder="UUID của hộ" autoComplete="off" />
        <Description>
          {kind === 'absence'
            ? 'Cư dân phải đang là thành viên của hộ này trong toàn bộ thời gian vắng mặt.'
            : 'Hộ mà cư dân tạm trú cùng. Cư dân cần được hộ này nhận trong toàn bộ thời gian tạm trú.'}
        </Description>
        <FieldError>{errors.householdId}</FieldError>
      </TextField>

      {kind === 'residence' ? (
        <ApartmentPicker
          value={values.apartmentId}
          onChange={(apartmentId) => patch({ apartmentId })}
          error={errors.apartmentId}
        />
      ) : null}

      <div className="grid gap-5 sm:grid-cols-2">
        <TextField
          value={values.startDate}
          onChange={(startDate) => patch({ startDate })}
          type="date"
          isInvalid={Boolean(errors.startDate)}
        >
          <Label>Ngày bắt đầu</Label>
          <Input />
          <FieldError>{errors.startDate}</FieldError>
        </TextField>

        <TextField
          value={values.expectedEndDate}
          onChange={(expectedEndDate) => patch({ expectedEndDate })}
          type="date"
          isInvalid={Boolean(errors.expectedEndDate)}
        >
          <Label>Ngày kết thúc dự kiến</Label>
          <Input />
          <FieldError>{errors.expectedEndDate}</FieldError>
        </TextField>
      </div>

      <TextField
        value={values.place}
        onChange={(place) => patch({ place })}
        isInvalid={Boolean(errors.place)}
      >
        <Label>{copy.placeLabel}</Label>
        <Input autoComplete="off" />
        <FieldError>{errors.place}</FieldError>
      </TextField>

      <TextField
        value={values.reason}
        onChange={(reason) => patch({ reason })}
        isInvalid={Boolean(errors.reason)}
      >
        <Label>Lý do</Label>
        <TextArea rows={3} />
        <FieldError>{errors.reason}</FieldError>
      </TextField>

      {generalError ? (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Description>{generalError}</Alert.Description>
          </Alert.Content>
        </Alert>
      ) : null}

      <div className="flex flex-wrap gap-2">
        <Button type="submit" variant="primary" isDisabled={isSubmitting}>
          {isSubmitting ? 'Đang lưu…' : `Đăng ký ${copy.title.toLowerCase()}`}
        </Button>
        <Link to={copy.listPath} className={buttonVariants({ variant: 'ghost' })}>
          Hủy
        </Link>
      </div>
    </Form>
  )
}
